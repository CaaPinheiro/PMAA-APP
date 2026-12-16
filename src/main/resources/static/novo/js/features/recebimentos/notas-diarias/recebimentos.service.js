import { apiGet, apiPost, apiDelete } from '../../../core/api-client.js';
import {
  listarTodosAgricultores,
  listarProdutosAtivos
} from '../../agricultores/agricultores.service.js';

export const TAMANHO_PAGINA = 10;

/**
 * Consulta paginada de recebimentos. O backend aplica filtros, pesquisa,
 * ordenação e paginação; este serviço apenas monta a query e delega ao
 * `api-client`.
 */
export function listarRecebimentos({
  agricultorId = '',
  dataInicial = '',
  dataFinal = '',
  q = '',
  page = 0,
  size = TAMANHO_PAGINA,
  sort = 'dataEntrega',
  direction = 'desc',
  signal
} = {}) {
  const parametros = new URLSearchParams({
    page: String(page),
    size: String(size),
    sort,
    direction: String(direction).toUpperCase()
  });

  const termo = (q || '').trim();
  if (termo) parametros.set('q', termo);
  if (agricultorId) parametros.set('agricultorId', String(agricultorId));
  if (dataInicial) parametros.set('dataInicial', dataInicial);
  if (dataFinal) parametros.set('dataFinal', dataFinal);

  return apiGet('/entregas-agricultor?' + parametros.toString(), { signal });
}

export function buscarRecebimento(id) {
  return apiGet('/entregas-agricultor/' + id);
}

export function criarRecebimento(dados) {
  return apiPost('/entregas-agricultor', dados);
}

/** @param {number|string} id */
export function excluirRecebimento(id) {
  return apiDelete('/entregas-agricultor/' + id);
}

export function listarFuncionariosOpcoes() {
  return apiGet('/funcionarios/opcoes');
}

export { listarTodosAgricultores, listarProdutosAtivos };
