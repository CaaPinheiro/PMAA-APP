import { apiGet, apiPost, apiPut, apiDelete } from '../../core/api-client.js';

/** Lista beneficiários ativos, ordenados pelo nome no backend. */
export function listarBeneficiarios() {
  return apiGet('/beneficiarios');
}

/** @param {number|string} id @returns {Promise<object>} */
export function buscarBeneficiario(id) {
  return apiGet('/beneficiarios/' + id);
}

/** @param {object} dados payload sem id ou situação */
export function criarBeneficiario(dados) {
  return apiPost('/beneficiarios', dados);
}

/** @param {number|string} id @param {object} dados payload completo sem id ou situação */
export function atualizarBeneficiario(id, dados) {
  return apiPut('/beneficiarios/' + id, dados);
}

/** Desativa logicamente o beneficiário. */
export function desativarBeneficiario(id) {
  return apiDelete('/beneficiarios/' + id);
}
