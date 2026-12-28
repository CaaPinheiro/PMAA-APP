import { apiGet, apiPost, apiDelete } from '../../../core/api-client.js';

export const TAMANHO_PAGINA = 10;

/**
 * Consulta a página resumida de entregas; filtros, pesquisa e ordenação são
 * aplicados pelo backend.
 * @param {{ beneficiarioId?: string|number, q?: string, page?: number, size?: number, signal?: AbortSignal }} [opcoes]
 */
export function listarEntregasCesta({
  beneficiarioId = '',
  q = '',
  page = 0,
  size = TAMANHO_PAGINA,
  signal
} = {}) {
  const parametros = new URLSearchParams({
    page: String(page),
    size: String(size)
  });
  if (beneficiarioId) parametros.set('beneficiarioId', String(beneficiarioId));
  const termo = q.trim();
  if (termo) parametros.set('q', termo);
  return apiGet('/entregas-cesta?' + parametros.toString(), { signal });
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
