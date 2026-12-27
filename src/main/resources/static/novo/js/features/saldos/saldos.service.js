import { apiDelete, apiGet, apiPost } from '../../core/api-client.js';
import { listarTodosAgricultores } from '../agricultores/agricultores.service.js';

/**
 * Consulta o saldo mensal calculado pelo backend para um agricultor.
 * @param {number|string} agricultorId
 * @param {number|string} mes
 * @param {number|string} ano
 * @param {{ signal?: AbortSignal }} [opcoes]
 */
export function consultarSaldoAgricultor(agricultorId, mes, ano, { signal } = {}) {
  const parametros = new URLSearchParams({
    mes: String(mes),
    ano: String(ano)
  });
  return apiGet('/saldos/agricultor/' + encodeURIComponent(agricultorId) + '?' + parametros.toString(), { signal });
}

/**
 * Consulta a visão geral de saldos calculada pelo backend para o período.
 * @param {number|string} mes
 * @param {number|string} ano
 * @param {{ signal?: AbortSignal }} [opcoes]
 */
export function consultarSaldosPeriodo(mes, ano, { signal } = {}) {
  const parametros = new URLSearchParams({
    mes: String(mes),
    ano: String(ano)
  });
  return apiGet('/saldos?' + parametros.toString(), { signal });
}

/** Lista os agricultores ativos para o seletor da tela. */
export function listarAgricultoresSaldo(opcoes = {}) {
  return listarTodosAgricultores(opcoes);
}

/**
 * Lista as autorizações de saldo persistidas.
 * @param {{ agricultorId?: number|string, signal?: AbortSignal }} [opcoes]
 */
export function listarPagamentos({ agricultorId, signal } = {}) {
  if (agricultorId) {
    const parametros = new URLSearchParams({
      agricultorId: String(agricultorId)
    });
    return apiGet('/pagamentos?' + parametros.toString(), { signal });
  }
  return apiGet('/pagamentos', { signal });
}

/**
 * Obtém o snapshot persistido de uma autorização.
 * @param {number|string} id
 * @param {{ signal?: AbortSignal }} [opcoes]
 */
export function buscarPagamento(id, { signal } = {}) {
  return apiGet('/pagamentos/' + encodeURIComponent(id), { signal });
}

/**
 * Registra uma autorização para o saldo calculado do agricultor no período.
 * @param {number|string} agricultorId
 * @param {number|string} mes
 * @param {number|string} ano
 */
export function autorizarSaldo(agricultorId, mes, ano) {
  return apiPost('/pagamentos/autorizar', {
    agricultorId: Number(agricultorId),
    mes: Number(mes),
    ano: Number(ano)
  });
}

/** Remove o registro de autorização sem representar uma operação bancária. */
export function cancelarPagamento(id) {
  return apiDelete('/pagamentos/' + encodeURIComponent(id));
}
