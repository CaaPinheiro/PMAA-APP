/**
 * Leitura e interpretação local do JWT.
 *
 * Responsabilidade exclusiva: decodificar o payload e informar se a sessão
 * guardada no navegador ainda é utilizável. Nada aqui é prova de autenticidade
 * ou de autorização — a assinatura, a validade e as permissões continuam sendo
 * verificadas pelo backend em cada requisição.
 *
 * O backend (`JwtService`) emite os claims `sub` (login), `papel`, `id`, `iat`
 * e `exp`. O papel usado pela interface vem do objeto `integrapmaa_usuario`
 * (resposta de login), evitando duas fontes para o mesmo dado.
 */

/** Margem para não usar um token que expiraria durante a requisição. */
const FOLGA_EXPIRACAO_MS = 30_000;

/**
 * Decodifica o payload Base64URL. Não valida assinatura.
 *
 * @param {string|null|undefined} token
 * @returns {Record<string, unknown>|null} `null` para token nulo, vazio,
 *   malformado ou com payload que não seja um objeto JSON.
 */
export function decodificarToken(token) {
  if (typeof token !== 'string' || token.trim() === '') return null;

  const partes = token.split('.');
  if (partes.length < 2 || !partes[1]) return null;

  try {
    const base64 = partes[1].replace(/-/g, '+').replace(/_/g, '/');
    const preenchido = base64 + '='.repeat((4 - (base64.length % 4)) % 4);

    const json = decodeURIComponent(
      atob(preenchido)
        .split('')
        .map((caractere) => '%' + caractere.charCodeAt(0).toString(16).padStart(2, '0'))
        .join('')
    );

    const payload = JSON.parse(json);
    if (!payload || typeof payload !== 'object' || Array.isArray(payload)) return null;

    return payload;
  } catch {
    return null;
  }
}

/**
 * Indica que a sessão guardada não deve ser restaurada.
 *
 * É considerado inutilizável:
 * - token nulo, vazio, malformado ou com payload ilegível;
 * - token sem `exp` numérico e finito (não é possível saber quando vence);
 * - token cujo `exp` já venceu ou vence dentro da margem de segurança.
 *
 * @param {string|null|undefined} token
 * @param {number} [agora] horário de referência em milissegundos (testes)
 */
export function tokenExpirado(token, agora = Date.now()) {
  const payload = decodificarToken(token);
  if (!payload) return true;

  const exp = payload.exp;
  if (typeof exp !== 'number' || !Number.isFinite(exp)) return true;

  return exp * 1000 <= agora + FOLGA_EXPIRACAO_MS;
}
