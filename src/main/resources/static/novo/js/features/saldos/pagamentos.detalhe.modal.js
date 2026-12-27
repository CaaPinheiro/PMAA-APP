import { el, substituirConteudo } from '../../shared/utils/dom.js';
import { abrirModal, atualizarConteudoModal } from '../../shared/components/modal.js';
import { criarListState } from '../../shared/components/list-state.js';
import { criarDataTable } from '../../shared/components/data-table.js';
import { criarIndicatorCard } from '../../shared/components/indicator-card.js';
import { formatarBRL } from '../../shared/utils/money.js';
import { formatarDocumento, formatarQuantidade, textoOuTraco } from '../../shared/utils/formatters.js';
import { formatarData, nomeDoMes } from '../../shared/utils/dates.js';
import { buscarPagamento } from './saldos.service.js';

export function abrirDetalhePagamento(id, snapshot = null) {
  const modal = abrirModal({
    titulo: 'Demonstrativo da autorização',
    descricao: 'Dados persistidos no momento da aprovação do saldo.',
    largura: 'larga',
    conteudo: criarListState({
      estado: 'carregando',
      mensagem: 'Carregando demonstrativo...'
    }),
    acoes: [
      {
        rotulo: 'Fechar',
        variante: 'secundaria',
        aoAcionar: (contexto) => contexto.fechar()
      }
    ]
  });

  if (snapshot && typeof snapshot === 'object') {
    renderizar(snapshot);
  } else {
    carregar();
  }

  async function carregar() {
    atualizarConteudoModal(
      modal,
      criarListState({
        estado: 'carregando',
        mensagem: 'Carregando demonstrativo...'
      })
    );

    try {
      const pagamento = await buscarPagamento(id);
      if (!pagamento || typeof pagamento !== 'object') {
        throw new Error('O demonstrativo retornado pelo servidor é inválido.');
      }
      renderizar(pagamento);
    } catch (erro) {
      const naoEncontrado = erro && erro.status === 404;
      atualizarConteudoModal(
        modal,
        criarListState({
          estado: 'erro',
          mensagem: naoEncontrado
            ? 'Autorização não encontrada.'
            : 'Não foi possível carregar o demonstrativo.',
          detalhe: naoEncontrado
            ? 'Este registro pode não existir mais.'
            : (erro && erro.message ? erro.message : null),
          aoTentarNovamente: naoEncontrado ? null : carregar
        })
      );
    }
  }

  function renderizar(pagamento) {
    const agricultor = pagamento.agricultor || {};
    const responsavel = pagamento.autorizadoPor || {};
    const periodo = `${nomeDoMes(pagamento.mesReferencia)} de ${pagamento.anoReferencia}`;

    const identificacao = el('dl', { class: 'pagamentos-detalhe__grade' }, [
      dado('Agricultor', textoOuTraco(agricultor.nome)),
      dado('CPF', formatarDocumento(agricultor.cpf)),
      dado('Nº DAP', textoOuTraco(agricultor.numeroDap)),
      dado('Período de referência', periodo),
      dado('Data da autorização', formatarData(pagamento.dataPagamento)),
      dado('Responsável pela autorização', textoOuTraco(responsavel.nome))
    ]);

    const indicadores = el('section', { class: 'pagamentos-detalhe__indicadores' }, [
      criarIndicatorCard({
        rotulo: 'Entregas',
        valor: pagamento.totalEntregas,
        formato: 'numero'
      }),
      criarIndicatorCard({
        rotulo: 'Quantidade total',
        valor: pagamento.quantidadeTotalKg,
        formato: 'quantidade',
        unidade: 'kg'
      }),
      criarIndicatorCard({
        rotulo: 'Valor autorizado',
        valor: pagamento.valorTotal,
        formato: 'moeda',
        destaque: true
      })
    ]);

    const itens = Array.isArray(pagamento.itens) ? pagamento.itens : [];
    const tabela = criarDataTable({
      colunas: [
        { chave: 'produto', rotulo: 'Produto', formatar: (item) => textoOuTraco(item.produto) },
        {
          chave: 'quantidadeKg',
          rotulo: 'Quantidade',
          alinhamento: 'fim',
          formatar: (item) => formatarQuantidade(item.quantidadeKg, { unidade: 'kg' })
        },
        {
          chave: 'precoUnitario',
          rotulo: 'Preço unitário/kg',
          alinhamento: 'fim',
          formatar: (item) => formatarBRL(item.precoUnitario)
        },
        {
          chave: 'subtotal',
          rotulo: 'Subtotal',
          alinhamento: 'fim',
          formatar: (item) => formatarBRL(item.subtotal)
        }
      ],
      linhas: itens,
      vazio: 'Este demonstrativo não possui produtos.',
      larguraMinima: 680
    });

    const rodape = el('tfoot', {}, [
      el('tr', {}, [
        el('th', { scope: 'row', text: 'Totais do demonstrativo' }),
        el('td', { class: 'is-numeric', text: formatarQuantidade(pagamento.quantidadeTotalKg, { unidade: 'kg' }) }),
        el('td', { class: 'is-numeric', text: '—' }),
        el('td', { class: 'is-numeric', text: formatarBRL(pagamento.valorTotal) })
      ])
    ]);
    tabela.elemento.querySelector('table').appendChild(rodape);

    atualizarConteudoModal(modal, [
      el('div', { class: 'pagamentos-detalhe' }, [
        identificacao,
        indicadores,
        el('section', { class: 'card pagamentos-detalhe__secao' }, [
          el('h3', { class: 'card__title', text: 'Produtos autorizados' }),
          tabela.elemento
        ]),
        el('p', {
          class: 'pagamentos-detalhe__nota',
          text: 'A autorização registra a aprovação do saldo no sistema. O pagamento financeiro é realizado externamente.'
        })
      ])
    ]);
  }
}

function dado(rotulo, valor) {
  return el('div', { class: 'pagamentos-detalhe__item' }, [
    el('dt', { class: 'pagamentos-detalhe__rotulo', text: rotulo }),
    el('dd', { class: 'pagamentos-detalhe__valor', text: valor })
  ]);
}
