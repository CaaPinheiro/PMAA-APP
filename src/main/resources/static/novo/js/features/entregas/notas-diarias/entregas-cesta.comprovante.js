import { el } from '../../../shared/utils/dom.js';
import { abrirModal } from '../../../shared/components/modal.js';
import { criarItensNota } from '../../../shared/components/itens-nota.js';
import { formatarData, formatarDataHora } from '../../../shared/utils/dates.js';
import { textoOuTraco } from '../../../shared/utils/formatters.js';

const IDENTIFICACAO = 'Integra PMAA – Programa Municipal de Aquisição de Alimentos';
const ORGAO = 'Prefeitura Municipal de Barcarena – PA · Secretaria Municipal de Assistência Social (SEMAS)';

/** Apresenta e imprime o comprovante de uma entrega. */
export function abrirComprovanteEntregaCesta(entrega) {
  const beneficiario = entrega.beneficiario || {};
  const responsavel = entrega.registradoPor;
  const itens = Array.isArray(entrega.itens) ? entrega.itens : [];
  const itensFormatados = itens.map((item) => ({
    produto: item.produto ? item.produto.nome : 'Produto removido',
    quantidade: numeroOuNulo(item.quantidadeKg),
    unidade: 'kg'
  }));
  const folha = el('article', { class: 'entregas-cesta-comprovante' }, [
    el('header', { class: 'entregas-cesta-comprovante__cabecalho' }, [
      el('h2', { text: 'COMPROVANTE DE ENTREGA DE CESTAS' }),
      el('p', { class: 'entregas-cesta-comprovante__orgao' }, [
        el('strong', { text: IDENTIFICACAO }),
        el('br'),
        ORGAO
      ])
    ]),
    el('dl', { class: 'entregas-cesta-comprovante__dados' }, [
      dado('Comprovante nº', String(entrega.id ?? '').padStart(6, '0')),
      dado('Entidade', textoOuTraco(beneficiario.nome)),
      dado('Responsável', textoOuTraco(beneficiario.responsavel)),
      dado('Data da entrega', formatarData(entrega.dataEntrega)),
      dado('Quantidade de cestas', Number.isFinite(Number(entrega.quantidadeCestas))
        ? String(entrega.quantidadeCestas)
        : '—'),
      dado('Entregue por', responsavel ? textoOuTraco(responsavel.nome) : '—')
    ]),
    criarItensNota({
      itens: itensFormatados,
      exibirValores: false,
      rotuloTotal: 'Total geral',
      rotuloQuantidade: 'Quantidade (kg)',
      mensagemVazio: 'Esta entrega não possui itens.'
    }).elemento,
    el('div', { class: 'entregas-cesta-comprovante__assinatura' }, [
      el('div', { class: 'entregas-cesta-comprovante__linha' }),
      el('p', { text: 'Assinatura do responsável pela entidade' })
    ]),
    el('footer', {
      class: 'entregas-cesta-comprovante__rodape',
      text: 'Documento gerado pelo Integra PMAA em ' + formatarDataHora(new Date())
    })
  ]);

  document.body.classList.add('entrega-cesta-imprimindo');
  abrirModal({
    titulo: 'Comprovante de entrega de cestas',
    descricao: 'Confira os dados antes de imprimir ou salvar em PDF.',
    largura: 'larga',
    conteudo: folha,
    aoFechar: () => document.body.classList.remove('entrega-cesta-imprimindo'),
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
  return el('div', { class: 'entregas-cesta-comprovante__dado' }, [
    el('dt', { text: rotulo }),
    el('dd', { text: valor })
  ]);
}

function numeroOuNulo(valor) {
  if (valor === null || valor === undefined || valor === '') return null;
  const numero = Number(valor);
  return Number.isFinite(numero) ? numero : null;
}
