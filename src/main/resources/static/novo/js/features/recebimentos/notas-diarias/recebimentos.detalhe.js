import { el } from '../../../shared/utils/dom.js';
import { abrirModal } from '../../../shared/components/modal.js';
import { criarItensNota } from '../../../shared/components/itens-nota.js';
import { formatarDocumento, textoOuTraco } from '../../../shared/utils/formatters.js';
import { formatarData } from '../../../shared/utils/dates.js';

export function abrirDetalheRecebimento(recebimento) {
  const agricultor = recebimento.agricultor || {};
  const responsavel = recebimento.registradoPor;

  const itens = (recebimento.itens || []).map((item) => {
    const quantidade = Number(item.quantidadeKg);
    const preco = Number(item.precoPraticado);
    return {
      produto: item.produto ? item.produto.nome : 'Produto removido',
      quantidade: Number.isFinite(quantidade) ? quantidade : null,
      unidade: 'kg',
      valorUnitario: Number.isFinite(preco) ? preco : null,
      subtotal: Number.isFinite(quantidade) && Number.isFinite(preco)
        ? Number((quantidade * preco).toFixed(2))
        : null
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
