import { apiGet } from '../../../core/api-client.js';

/**
 * Consulta a consolidação mensal calculada pelo backend.
 *
 * @param {number} mes
 * @param {number} ano
 * @param {{ signal?: AbortSignal }} [opcoes]
 */
export function buscarRelatorioNotasMensais(mes, ano, { signal } = {}) {
  const parametros = new URLSearchParams({ mes: String(mes), ano: String(ano) });
  return apiGet('/relatorios/entregas-agricultores?' + parametros.toString(), { signal });
}
