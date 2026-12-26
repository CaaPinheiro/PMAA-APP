import { apiGet, apiPost, apiPut, apiDelete } from '../../core/api-client.js';

/** Lista os produtos ativos, em ordem definida pelo backend. */
export function listarProdutos() {
  return apiGet('/produtos');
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
