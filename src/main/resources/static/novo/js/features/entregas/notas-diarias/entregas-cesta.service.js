import { apiGet, apiPost, apiDelete } from '../../../core/api-client.js';

/**
 * Lista as entregas em ordem definida pelo backend, com filtro opcional.
 * @param {string|number} [beneficiarioId]
 * @param {{ signal?: AbortSignal }} [opcoes]
 */
export function listarEntregasCesta(beneficiarioId = '', { signal } = {}) {
  const parametros = new URLSearchParams();
  if (beneficiarioId) parametros.set('beneficiarioId', String(beneficiarioId));
  const query = parametros.toString();
  return apiGet('/entregas-cesta' + (query ? '?' + query : ''), { signal });
}

/** @param {number|string} id */
export function buscarEntregaCesta(id) {
  return apiGet('/entregas-cesta/' + id);
}

/** @param {object} dados */
export function criarEntregaCesta(dados) {
  return apiPost('/entregas-cesta', dados);
}

/** @param {number|string} id */
export function excluirEntregaCesta(id) {
  return apiDelete('/entregas-cesta/' + id);
}
