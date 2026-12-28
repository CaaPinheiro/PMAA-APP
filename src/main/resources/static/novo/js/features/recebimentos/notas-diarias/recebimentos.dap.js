import { formatarData } from '../../../shared/utils/dates.js';
import { textoOuTraco } from '../../../shared/utils/formatters.js';

/**
 * Retorna um aviso somente quando o DTO confirma explicitamente DAP vencida.
 * Datas ausentes ou inválidas, por si só, não são tratadas como vencimento.
 */
export function mensagemDapVencida(agricultor) {
  if (!agricultor || agricultor.dapVencida !== true) return null;

  const nome = textoOuTraco(agricultor.nome, { vazio: '' });
  const validade = formatarData(agricultor.validadeDap, { vazio: '' });
  const identificacao = nome ? ` de ${nome}` : '';
  const data = validade ? ` desde ${validade}` : '';
  return `A DAP${identificacao} está vencida${data}.`;
}
