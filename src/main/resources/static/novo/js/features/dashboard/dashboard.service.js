import { apiGet } from '../../core/api-client.js';

/**
 * Erro de período incompleto, distinto de uma falha HTTP.
 */
export class PeriodoIncompletoError extends Error {
  constructor() {
    super('Selecione mês e ano para aplicar o período.');
    this.name = 'PeriodoIncompletoError';
  }
}

/**
 * Consulta o resumo do Dashboard.
 * Sem `mes`/`ano`, o backend escolhe o período inicial.
 *
 * @param {{ mes?: number|string|null, ano?: number|string|null,
 *           signal?: AbortSignal }} [opcoes]
 * @returns {Promise<object>}
 * @throws {PeriodoIncompletoError} quando apenas um dos campos é informado.
 */
export function buscarResumo({ mes = null, ano = null, signal } = {}) {
  const temMes = mes !== null && mes !== undefined && mes !== '';
  const temAno = ano !== null && ano !== undefined && ano !== '';

  if (temMes !== temAno) {
    throw new PeriodoIncompletoError();
  }

  const parametros = new URLSearchParams();
  if (temMes) {
    parametros.set('mes', String(mes));
    parametros.set('ano', String(ano));
  }

  const consulta = parametros.toString();
  return apiGet('/relatorios/resumo' + (consulta ? '?' + consulta : ''), { signal });
}

export function listarAnosDashboard({ signal } = {}) {
  return apiGet('/relatorios/anos', { signal });
}
