/**
 * Gerenciamento da sessão local.
 *
 * Preserva a estratégia atual: JWT em `localStorage` (`integrapmaa_token`) e
 * dados de apresentação do usuário em `integrapmaa_usuario`, os mesmos usados
 * pelo frontend legado. A autenticação real é sempre do backend; aqui apenas
 * decidimos se a sessão guardada ainda pode ser exibida.
 *
 * Persistência em `session-store.js`, leitura do token em `jwt.js`.
 *
 * `restaurarSessao()` é o único ponto de verificação local: devolve o usuário
 * quando a sessão pode ser exibida e `null` (limpando o armazenamento) caso
 * contrário. Não há uma segunda função booleana para a mesma regra.
 */
import { STORAGE_KEYS } from './config.js';
import { apiPost, apiGet, reiniciarNotificacaoSessao, request } from './api-client.js';
import { decodificarToken, tokenExpirado } from './jwt.js';
import { gravarToken, gravarUsuario, lerToken, lerUsuario, limparSessao } from './session-store.js';

let tokenVerificado = null;

/** @returns {{ id:number, nome:string, cargo?:string, papel:string } | null} */
export function getCurrentUser() {
  return lerUsuario();
}

/**
 * Recupera a sessão guardada e confirma o estado atual no backend:
 *
 * 1. existe token?
 * 2. o token é legível e está dentro da validade (`exp`)?
 * 3. `/auth/me` confirma que a conta continua ativa e atualiza seus dados?
 *
 * Em caso de 401 a sessão local é descartada. Falhas de rede são propagadas,
 * sem declarar a sessão válida nem destruir as credenciais locais.
 *
 * @returns {{ id:number, nome:string, cargo?:string, papel:string } | null}
 */
export async function restaurarSessao() {
  const token = lerToken();

  if (!token) {
    if (lerUsuario()) logoutLocal();
    return null;
  }

  if (tokenExpirado(token)) {
    logoutLocal();
    return null;
  }

  if (tokenVerificado === token) return lerUsuario();

  try {
    const usuario = await apiGet('/auth/me', { sessao: false });
    if (!usuario || usuario.id == null || !usuario.papel) {
      throw new Error('O servidor devolveu dados de usuário inválidos.');
    }
    gravarUsuario({
      id: usuario.id,
      nome: usuario.nome,
      cargo: usuario.cargo,
      papel: usuario.papel
    });
    tokenVerificado = token;
    return lerUsuario();
  } catch (erro) {
    if (erro && erro.status === 401) {
      logoutLocal();
      registrarAviso('Sua sessão expirou. Entre novamente.');
      return null;
    }
    throw erro;
  }
}

/**
 * Autentica no backend e grava a sessão no mesmo formato do frontend legado.
 *
 * @param {string} usuario
 * @param {string} senha
 */
export async function login(usuario, senha) {
  const dados = await request('POST', '/auth/login', {
    body: { login: usuario, senha },
    sessao: false
  });

  if (!dados || !dados.token) {
    throw new Error('Resposta de login inválida.');
  }

  // Sem `exp` não é possível gerenciar a validade da sessão no navegador.
  if (!decodificarToken(dados.token) || tokenExpirado(dados.token)) {
    throw new Error('O servidor devolveu um token inválido. Tente novamente.');
  }

  gravarToken(dados.token);
  gravarUsuario({
    id: dados.id,
    nome: dados.nome,
    cargo: dados.cargo,
    papel: dados.papel
  });

  tokenVerificado = dados.token;
  reiniciarNotificacaoSessao();
  return lerUsuario();
}

/** Invalida a sessão no servidor antes de remover os dados locais. */
export async function logout() {
  if (!lerToken()) {
    logoutLocal();
    return true;
  }

  try {
    await apiPost('/auth/logout', {}, { sessao: false });
    logoutLocal();
    return true;
  } catch (erro) {
    if (erro && erro.status === 401) {
      logoutLocal();
      return false;
    }
    throw erro;
  }
}

/** Descarta dados locais após 401, troca de senha ou sessão já revogada. */
export function logoutLocal() {
  tokenVerificado = null;
  limparSessao();
}

/** Guarda um aviso para ser exibido na próxima tela de login. */
export function registrarAviso(mensagem) {
  if (mensagem) sessionStorage.setItem(STORAGE_KEYS.notice, mensagem);
}

/** Lê e remove o aviso pendente da tela de login. */
export function consumirAviso() {
  const aviso = sessionStorage.getItem(STORAGE_KEYS.notice);
  if (aviso) sessionStorage.removeItem(STORAGE_KEYS.notice);
  return aviso;
}

export function changePassword(senhaAtual, novaSenha) {
  return apiPost('/auth/trocar-senha', { senhaAtual, novaSenha });
}
