import { el } from '../../../shared/utils/dom.js';
import { abrirModal } from '../../../shared/components/modal.js';
import { criarItensNota } from '../../../shared/components/itens-nota.js';
import { formatarData, formatarDataHora } from '../../../shared/utils/dates.js';
import {
  formatarDocumento,
  textoOuTraco
} from '../../../shared/utils/formatters.js';
import {
  calcularSubtotalCentavos,
  calcularTotalCentavos,
  formatarCentavosBRL,
  formatarPrecoBRL,
  formatarQuantidadeKg3,
  formatarTotalQuantidadeKg
} from './recebimentos.calculos.js';

const IDENTIFICACAO = 'Integra PMAA – Programa Municipal de Aquisição de Alimentos';

/**
 * Prepara os dados persistidos para apresentação sem usar seleções locais nem
 * recalcular valores fora do utilitário compartilhado da feature.
 */
export function prepararDadosComprovante(recebimento) {
  const agricultor = recebimento.agricultor || {};
  const itensOriginais = Array.isArray(recebimento.itens) ? recebimento.itens : [];
  const itens = itensOriginais.map((item) => ({
    produto: item.produto ? item.produto.nome : 'Produto removido',
    quantidade: item.quantidadeKg,
    unidade: 'kg',
    quantidadeFormatada: formatarQuantidadeKg3(item.quantidadeKg),
    valorUnitarioFormatado: formatarPrecoBRL(item.precoPraticado),
    subtotalFormatado: formatarCentavosBRL(
      calcularSubtotalCentavos(item.quantidadeKg, item.precoPraticado)
    )
  }));
  const totalCentavos = calcularTotalCentavos(itensOriginais.map((item) => ({
    quantidadeKg: item.quantidadeKg,
    precoPraticado: item.precoPraticado
  })));

  return {
    id: recebimento.id,
    agricultor: {
      nome: agricultor.nome,
      cpf: formatarDocumento(agricultor.cpf),
      numeroDap: agricultor.numeroDap
    },
    dataEntrega: recebimento.dataEntrega,
    registradoPor: recebimento.registradoPor || null,
    itens,
    totalQuantidadeFormatado: formatarTotalQuantidadeKg(
      itensOriginais.map((item) => item.quantidadeKg)
    ),
    totalValorFormatado: formatarCentavosBRL(totalCentavos)
  };
}

/** Apresenta o comprovante e oferece a impressão somente após ação explícita. */
export function abrirComprovanteRecebimento(recebimento) {
  const dados = prepararDadosComprovante(recebimento);
  const responsavel = dados.registradoPor;
  const numero = dados.id === null || dados.id === undefined || dados.id === ''
    ? '—'
    : String(dados.id).padStart(6, '0');

  const folha = el('article', { class: 'recebimentos-comprovante' }, [
    el('header', { class: 'recebimentos-comprovante__cabecalho' }, [
      el('h2', { text: 'COMPROVANTE DE RECEBIMENTO DIÁRIO' }),
      el('p', { class: 'recebimentos-comprovante__orgao' }, [
        el('strong', { text: IDENTIFICACAO })
      ])
    ]),
    el('dl', { class: 'recebimentos-comprovante__dados' }, [
      dado('Recebimento nº', numero),
      dado('Agricultor', textoOuTraco(dados.agricultor.nome)),
      dado('CPF', dados.agricultor.cpf),
      dado('Nº DAP', textoOuTraco(dados.agricultor.numeroDap)),
      dado('Data do recebimento', formatarData(dados.dataEntrega)),
      dado('Registrado por', responsavel ? textoOuTraco(responsavel.nome) : '—')
    ]),
    criarItensNota({
      itens: dados.itens,
      exibirValores: true,
      rotuloTotal: 'Total do recebimento',
      rotuloQuantidade: 'Quantidade (kg)',
      totalQuantidadeFormatado: dados.totalQuantidadeFormatado,
      totalValorFormatado: dados.totalValorFormatado,
      mensagemVazio: 'Este recebimento não possui itens.'
    }).elemento,
    el('div', { class: 'recebimentos-comprovante__assinaturas' }, [
      assinatura('Agricultor'),
      assinatura(responsavel && responsavel.nome
        ? `Responsável pelo registro: ${responsavel.nome}`
        : 'Responsável pelo registro')
    ]),
    el('footer', {
      class: 'recebimentos-comprovante__rodape',
      text: `Documento gerado pelo Integra PMAA em ${formatarDataHora(new Date())}`
    })
  ]);

  document.body.classList.add('recebimento-imprimindo');
  abrirModal({
    titulo: 'Comprovante de recebimento',
    descricao: 'Confira os dados antes de imprimir ou salvar em PDF.',
    largura: 'larga',
    conteudo: folha,
    aoFechar: () => document.body.classList.remove('recebimento-imprimindo'),
    acoes: [
      {
        rotulo: 'Fechar',
        variante: 'secundaria',
        aoAcionar: (contexto) => contexto.fechar()
      },
      {
        rotulo: 'Imprimir / Salvar em PDF',
        variante: 'primaria',
        fecharAoAcionar: false,
        aoAcionar: () => window.print()
      }
    ]
  });
}

function dado(rotulo, valor) {
  return el('div', { class: 'recebimentos-comprovante__dado' }, [
    el('dt', { text: rotulo }),
    el('dd', { text: valor })
  ]);
}

function assinatura(rotulo) {
  return el('div', { class: 'recebimentos-comprovante__assinatura' }, [
    el('div', { class: 'recebimentos-comprovante__linha' }),
    el('p', { text: rotulo })
  ]);
}
