import { apiGet } from '../../../core/api-client.js';

/**
 * Consulta a consolidação mensal de distribuição de cestas.
 *
 * @param {number} mes
 * @param {number} ano
 * @param {{ signal?: AbortSignal }} [opcoes]
 */
export function buscarRelatorioDistribuicaoCestas(mes, ano, { signal } = {}) {
  const parametros = new URLSearchParams({ mes: String(mes), ano: String(ano) });
  return apiGet('/relatorios/distribuicao-cestas?' + parametros.toString(), { signal });
}
