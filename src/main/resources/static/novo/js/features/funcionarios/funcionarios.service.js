import { apiGet, apiPost, apiPut } from '../../core/api-client.js';

/** Lista funcionários ativos e inativos, ordenados por nome no backend. */
export function listarFuncionarios() {
  return apiGet('/funcionarios');
}

/** @param {{ nome: string, cargo: string, login: string, senha: string, papel: string }} dados */
export function criarFuncionario(dados) {
  return apiPost('/funcionarios', dados);
}

/** @param {number|string} id @param {{ nome: string, cargo: string, papel: string }} dados */
export function atualizarFuncionario(id, dados) {
  return apiPut('/funcionarios/' + id, dados);
}

/** @param {number|string} id @param {string} senha */
export function redefinirSenhaFuncionario(id, senha) {
  return apiPut('/funcionarios/' + id + '/senha', { senha });
}

/** @param {number|string} id */
export function alternarAtivoFuncionario(id) {
  return apiPut('/funcionarios/' + id + '/alternar-ativo');
}
