import { el } from '../../../shared/utils/dom.js';
import { abrirModal } from '../../../shared/components/modal.js';
import { criarItensNota } from '../../../shared/components/itens-nota.js';
import { formatarDocumento, textoOuTraco } from '../../../shared/utils/formatters.js';
import { formatarData } from '../../../shared/utils/dates.js';
import { abrirComprovanteRecebimento } from './recebimentos.comprovante.js';
import {
  calcularSubtotalCentavos,
  calcularTotalCentavos,
  formatarCentavosBRL,
  formatarPrecoBRL,
  formatarQuantidadeKg3,
  formatarTotalQuantidadeKg
} from './recebimentos.calculos.js';

export function abrirDetalheRecebimento(recebimento) {
  const agricultor = recebimento.agricultor || {};
  const responsavel = recebimento.registradoPor;

  const itensOriginais = recebimento.itens || [];
  const itens = itensOriginais.map((item) => {
    const subtotalCentavos = calcularSubtotalCentavos(item.quantidadeKg, item.precoPraticado);
    return {
      produto: item.produto ? item.produto.nome : 'Produto removido',
      quantidade: item.quantidadeKg,
      unidade: 'kg',
      quantidadeFormatada: formatarQuantidadeKg3(item.quantidadeKg),
      valorUnitarioFormatado: formatarPrecoBRL(item.precoPraticado),
      subtotalFormatado: formatarCentavosBRL(subtotalCentavos)
    };
  });

  const conteudo = el('div', { class: 'recebimentos-detalhe' }, [
    el('dl', { class: 'recebimentos-detalhe__grade' }, [
      itemDetalhe('Agricultor', textoOuTraco(agricultor.nome)),
      itemDetalhe('CPF', formatarDocumento(agricultor.cpf)),
      itemDetalhe('Nº DAP', textoOuTraco(agricultor.numeroDap)),
      itemDetalhe('Data do recebimento', formatarData(recebimento.dataEntrega)),
      itemDetalhe(
        'Recebido por',
        responsavel ? textoOuTraco(responsavel.nome) : '—'
      ),
      itemDetalhe('Cargo', responsavel ? textoOuTraco(responsavel.cargo) : '—')
    ]),
    criarItensNota({
      itens,
      exibirValores: true,
      rotuloTotal: 'Total geral',
      totalQuantidadeFormatado: formatarTotalQuantidadeKg(itensOriginais.map((item) => item.quantidadeKg)),
      totalValorFormatado: formatarCentavosBRL(calcularTotalCentavos(itensOriginais.map((item) => ({
        quantidadeKg: item.quantidadeKg,
        precoPraticado: item.precoPraticado
      })))),
      mensagemVazio: 'Este recebimento não possui itens.'
    }).elemento
  ]);

  abrirModal({
    titulo: 'Detalhe do recebimento',
    descricao: 'Dados completos da nota diária.',
    largura: 'larga',
    conteudo,
    acoes: [
      {
        rotulo: 'Comprovante',
        variante: 'primaria',
        aoAcionar: (contexto) => {
          contexto.fechar();
          abrirComprovanteRecebimento(recebimento);
        }
      },
      {
        rotulo: 'Fechar',
        variante: 'secundaria',
        aoAcionar: (contexto) => contexto.fechar()
      }
    ]
  });
}

function itemDetalhe(rotulo, valor) {
  return el('div', { class: 'recebimentos-detalhe__item' }, [
    el('dt', { class: 'recebimentos-detalhe__rotulo', text: rotulo }),
    el('dd', { class: 'recebimentos-detalhe__valor', text: valor })
  ]);
}
