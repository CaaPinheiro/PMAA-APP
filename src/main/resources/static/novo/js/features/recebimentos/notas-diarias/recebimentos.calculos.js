import { formatarBRL } from '../../../shared/utils/money.js';

const ESCALA_QUANTIDADE = 3;
const ESCALA_PRECO = 2;
const FATOR_QUANTIDADE = 10n ** BigInt(ESCALA_QUANTIDADE);
const FATOR_PRECO = 10n ** BigInt(ESCALA_PRECO);
const FATOR_SUBCENTAVO = FATOR_QUANTIDADE;

/**
 * Converte um decimal para unidades inteiras com HALF_UP, sem operações
 * aritméticas em ponto flutuante.
 */
function paraUnidades(valor, escala) {
  if (valor === null || valor === undefined || valor === '') return null;

  const texto = String(valor).trim().replace(',', '.');
  const partes = texto.match(/^([+-]?)(\d+)(?:\.(\d*))?(?:[eE]([+-]?\d+))?$/);
  if (!partes || texto.length > 128) return null;

  const sinal = partes[1] === '-' ? -1n : 1n;
  const fracao = partes[3] || '';
  const expoente = Number(partes[4] || 0);
  if (!Number.isSafeInteger(expoente) || Math.abs(expoente) > 32) return null;

  const digitos = (partes[2] + fracao).replace(/^0+(?=\d)/, '');
  const deslocamento = escala + expoente - fracao.length;
  if (Math.abs(deslocamento) > 128) return null;

  const inteiro = BigInt(digitos || '0');
  if (deslocamento >= 0) {
    return sinal * inteiro * (10n ** BigInt(deslocamento));
  }

  const divisor = 10n ** BigInt(-deslocamento);
  const quociente = inteiro / divisor;
  const resto = inteiro % divisor;
  const arredondado = resto * 2n >= divisor ? quociente + 1n : quociente;
  return sinal * arredondado;
}

/**
 * Calcula quantity × practiced price e arredonda para centavos com HALF_UP.
 * Quantidades seguem escala de 3 casas; preços, de 2.
 *
 * @returns {bigint|null} subtotal em centavos ou null para entrada inválida
 */
export function calcularSubtotalCentavos(quantidadeKg, precoPraticado) {
  const quantidade = paraUnidades(quantidadeKg, ESCALA_QUANTIDADE);
  const preco = paraUnidades(precoPraticado, ESCALA_PRECO);
  if (quantidade === null || preco === null) return null;

  const produto = quantidade * preco;
  const sinal = produto < 0n ? -1n : 1n;
  const absoluto = produto < 0n ? -produto : produto;
  const arredondado = (absoluto + FATOR_SUBCENTAVO / 2n) / FATOR_SUBCENTAVO;
  return sinal * arredondado;
}

/** Soma subtotais já arredondados, tal como o domínio do backend. */
export function calcularTotalCentavos(itens = []) {
  return itens.reduce((total, item) => {
    const subtotal = calcularSubtotalCentavos(item.quantidadeKg, item.precoPraticado);
    return subtotal === null ? total : total + subtotal;
  }, 0n);
}

/** Soma quantidades já normalizadas à precisão de três casas do backend. */
export function calcularTotalQuantidadeKg(quantidades = []) {
  const total = quantidades.reduce((soma, quantidade) => {
    const unidades = paraUnidades(quantidade, ESCALA_QUANTIDADE);
    return unidades === null ? soma : soma + unidades;
  }, 0n);
  return Number(total) / Number(FATOR_QUANTIDADE);
}

function formatarInteiroMilhares(inteiro) {
  const negativo = inteiro < 0n;
  const absoluto = negativo ? -inteiro : inteiro;
  const texto = absoluto.toString().replace(/\B(?=(\d{3})+(?!\d))/g, '.');
  return negativo ? '-' + texto : texto;
}

/** Formata centavos inteiros diretamente, sem converter para Number. */
export function formatarCentavosBRL(centavos) {
  if (typeof centavos !== 'bigint') return formatarBRL(null);
  const negativo = centavos < 0n;
  const absoluto = negativo ? -centavos : centavos;
  const inteiro = absoluto / FATOR_PRECO;
  const fracao = (absoluto % FATOR_PRECO).toString().padStart(ESCALA_PRECO, '0');
  return `R$\u00a0${negativo ? '-' : ''}${formatarInteiroMilhares(inteiro)},${fracao}`;
}

/** Formata uma quantidade na escala de tres casas sem passar por Number. */
export function formatarQuantidadeKg3(valor) {
  const unidades = paraUnidades(valor, ESCALA_QUANTIDADE);
  if (unidades === null) return '—';
  const negativo = unidades < 0n;
  const absoluto = negativo ? -unidades : unidades;
  const inteiro = absoluto / FATOR_QUANTIDADE;
  const fracao = (absoluto % FATOR_QUANTIDADE).toString().padStart(ESCALA_QUANTIDADE, '0');
  return `${negativo ? '-' : ''}${formatarInteiroMilhares(inteiro)},${fracao} kg`;
}

/** Formata um preco na escala de duas casas sem passar por Number. */
export function formatarPrecoBRL(valor) {
  const centavos = paraUnidades(valor, ESCALA_PRECO);
  return centavos === null ? '—' : formatarCentavosBRL(centavos);
}

/** Formata o total de quantidades diretamente a partir dos itens. */
export function formatarTotalQuantidadeKg(quantidades = []) {
  const total = quantidades.reduce((soma, quantidade) => {
    const unidades = paraUnidades(quantidade, ESCALA_QUANTIDADE);
    return unidades === null ? soma : soma + unidades;
  }, 0n);
  const negativo = total < 0n;
  const absoluto = negativo ? -total : total;
  const inteiro = absoluto / FATOR_QUANTIDADE;
  const fracao = (absoluto % FATOR_QUANTIDADE).toString().padStart(ESCALA_QUANTIDADE, '0');
  return `${negativo ? '-' : ''}${formatarInteiroMilhares(inteiro)},${fracao} kg`;
}
