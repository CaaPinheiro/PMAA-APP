/**
 * Normaliza texto para comparação de busca: remove diacríticos, converte para
 * minúsculas no padrão pt-BR e trata valores nulos/vazios como string vazia.
 *
 * @param {unknown} valor
 * @returns {string}
 */
export function normalizarTexto(valor) {
  return String(valor ?? '')
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLocaleLowerCase('pt-BR');
}
