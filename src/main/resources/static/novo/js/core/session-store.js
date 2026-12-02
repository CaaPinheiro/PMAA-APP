/**
 * Persistência da sessão no navegador.
 *
 * Único módulo que conhece as chaves e o formato gravado em `localStorage`,
 * mantendo a compatibilidade com o frontend legado. Não interpreta o token nem
 * decide se a sessão é válida — isso é responsabilidade de `jwt.js` e `auth.js`.
 */
import { STORAGE_KEYS } from './config.js';

export function lerToken() {
  return localStorage.getItem(STORAGE_KEYS.token);
}

/** @param {string} token */
export function gravarToken(token) {
  localStorage.setItem(STORAGE_KEYS.token, token);
}

/**
 * Dados de apresentação do usuário (resposta do login).
 *
 * @returns {{ id:number, nome:string, cargo?:string, papel:string } | null}
 */
export function lerUsuario() {
  const bruto = localStorage.getItem(STORAGE_KEYS.user);
  if (!bruto) return null;

  try {
    const usuario = JSON.parse(bruto);
    return usuario && typeof usuario === 'object' && !Array.isArray(usuario) ? usuario : null;
  } catch {
    return null;
  }
}

/**
 * @param {{ id:number, nome:string, cargo?:string, papel:string }} usuario
 */
export function gravarUsuario(usuario) {
  localStorage.setItem(STORAGE_KEYS.user, JSON.stringify(usuario));
}

/** Remove token e usuário. */
export function limparSessao() {
  localStorage.removeItem(STORAGE_KEYS.token);
  localStorage.removeItem(STORAGE_KEYS.user);
}
