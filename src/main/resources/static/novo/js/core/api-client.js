import { API_BASE, MENSAGENS } from './config.js';
import { tokenExpirado } from './jwt.js';
import { lerToken } from './session-store.js';

/** Erro normalizado de uma chamada à API. */
export class ApiError extends Error {
  constructor(mensagem, status, corpo) {
    super(mensagem);
    this.name = 'ApiError';
    this.status = status;
    this.corpo = corpo;
  }
}

/**
 * Handler executado quando a API rejeita a sessão (401, ou 403 com token local
 * já vencido). Registrado por `app.js` para evitar dependência circular entre o
 * cliente HTTP e a sessão.
 */
let aoExpirarSessao = null;

/**
 * Evita avisos e redirecionamentos repetidos quando várias requisições falham
 * ao mesmo tempo por sessão expirada.
 */
let sessaoExpiradaNotificada = false;

export function definirHandlerSessaoExpirada(handler) {
  aoExpirarSessao = handler;
  sessaoExpiradaNotificada = false;
}

/** Reabilita a notificação após um novo login. */
export function reiniciarNotificacaoSessao() {
  sessaoExpiradaNotificada = false;
}

function notificarSessaoExpirada() {
  if (sessaoExpiradaNotificada) return;
  sessaoExpiradaNotificada = true;
  if (aoExpirarSessao) aoExpirarSessao();
}

/**
 * Única camada de fetch da aplicação.
 * @param {string} metodo
 * @param {string} caminho caminho relativo à API (ex.: '/agricultores')
 * @param {{ body?: unknown, headers?: Record<string,string>, signal?: AbortSignal,
 *           sessao?: boolean }} [opcoes]
 *   `sessao: false` identifica chamadas públicas (login), que não devem
 *   disparar o tratamento de sessão expirada.
 */
export async function request(metodo, caminho, opcoes = {}) {
  const { body, headers = {}, signal, sessao = true } = opcoes;
  const url = caminho.startsWith('/') ? API_BASE + caminho : caminho;

  const config = {
    method: metodo,
    headers: { 'Content-Type': 'application/json', ...headers },
    signal
  };

  const token = lerToken();
  if (token) config.headers.Authorization = 'Bearer ' + token;
  if (body !== undefined) config.body = JSON.stringify(body);

  let resposta;
  try {
    resposta = await fetch(url, config);
  } catch (erro) {
    if (erro && erro.name === 'AbortError') throw erro;
    throw new ApiError('Não foi possível falar com o servidor. Ele ainda está rodando?', 0, null);
  }

  if (resposta.status === 204) return null;

  const dados = await resposta.json().catch(() => null);

  // 401: requisição sem autenticação válida. A sessão local deixa de valer.
  if (resposta.status === 401) {
    if (sessao) notificarSessaoExpirada();
    throw new ApiError(
      (dados && dados.mensagem) || MENSAGENS.sessaoExpirada,
      401,
      dados
    );
  }

  // 403: usuário identificado sem permissão para a operação. O backend atual
  // não possui ponto de entrada 401, então requisições sem autenticação válida
  // também chegam como 403; nesse caso o token local já está vencido (ou é
  // ilegível) e a sessão precisa ser encerrada. Fora disso, apenas informamos.
  if (resposta.status === 403 && sessao) {
    if (token && tokenExpirado(token)) {
      notificarSessaoExpirada();
      throw new ApiError(MENSAGENS.sessaoExpirada, 403, dados);
    }

    throw new ApiError(
      (dados && dados.mensagem) || MENSAGENS.acessoNegado,
      403,
      dados
    );
  }

  if (!resposta.ok) {
    throw new ApiError(
      (dados && dados.mensagem) || 'Erro ' + resposta.status,
      resposta.status,
      dados
    );
  }

  return dados;
}

export const apiGet = (caminho, opcoes) => request('GET', caminho, opcoes);
export const apiPost = (caminho, body, opcoes) => request('POST', caminho, { ...opcoes, body });
export const apiPut = (caminho, body, opcoes) => request('PUT', caminho, { ...opcoes, body });
export const apiDelete = (caminho, opcoes) => request('DELETE', caminho, opcoes);
