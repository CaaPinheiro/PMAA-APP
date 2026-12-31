import { apiGet, apiPost, apiPut, apiDelete } from '../../core/api-client.js';

/**
 * Lista os produtos ativos, em ordem definida pelo backend.
 * @param {string} [q] termo de busca (acentos e caixa sao ignorados no backend)
 * @param {{ signal?: AbortSignal }} [opcoes]
 */
export function listarProdutos(q = '', { signal } = {}) {
  const termo = (q || '').trim();
  const caminho = termo ? '/produtos?q=' + encodeURIComponent(termo) : '/produtos';
  return apiGet(caminho, { signal });
}

/** @param {{ nome: string, precoKg: number }} dados */
export function criarProduto(dados) {
  return apiPost('/produtos', dados);
}

/** @param {number|string} id @param {{ nome: string, precoKg: number }} dados */
export function atualizarProduto(id, dados) {
  return apiPut('/produtos/' + id, dados);
}

/** Desativa logicamente o produto. */
export function desativarProduto(id) {
  return apiDelete('/produtos/' + id);
}
