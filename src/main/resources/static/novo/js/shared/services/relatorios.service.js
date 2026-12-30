import { apiGet } from '../../core/api-client.js';

/**
 * Anos que possuem recebimentos de agricultores registrados, usados nos
 * filtros de período dos relatórios e das notas diárias.
 */
export function listarAnosComRecebimentos({ signal } = {}) {
  return apiGet('/relatorios/entregas-agricultores/anos', { signal });
}
