import { el, substituirConteudo } from '../../../shared/utils/dom.js';
import { criarPageHeader } from '../../../layout/page-header.js';
import { criarDataTable } from '../../../shared/components/data-table.js';
import { criarListState } from '../../../shared/components/list-state.js';
import { formatarBRL } from '../../../shared/utils/money.js';
import { formatarData, nomeDoMes, opcoesDeAno } from '../../../shared/utils/dates.js';
import { formatarQuantidade } from '../../../shared/utils/formatters.js';
import { criarPeriodo } from '../../dashboard/dashboard.periodo.js';
import { listarAnosComRecebimentos } from '../../../shared/services/relatorios.service.js';
import { buscarRelatorioNotasMensais } from './notas-mensais.service.js';

export function renderizarNotasMensais() {
  let sequencia = 0;
  let controlador = null;
  let carregando = false;

  const periodo = criarPeriodo({
    idPrefixo: 'notas-mensais-periodo',
    rotulo: 'Período do relatório',
    opcoesAno: [],
    aoAplicar: ({ mes, ano }) => carregarRelatorio(mes, ano)
  });

  const botaoImprimir = el('button', {
    type: 'button',
    class: 'btn btn--secondary',
    text: 'Imprimir / Salvar em PDF',
    hidden: true,
    onClick: imprimirRelatorio
  });
  const cabecalho = criarPageHeader({
    titulo: 'Notas mensais',
    descricao: 'Consolidação mensal dos recebimentos realizados pelos agricultores.',
    acoes: [botaoImprimir]
  });

  const resultado = el('section', {
    class: 'notas-mensais__resultado',
    'aria-live': 'polite',
    'aria-busy': 'true'
  });
  const raiz = el('div', { class: 'notas-mensais' }, [
    cabecalho,
    el('section', { class: 'card notas-mensais__controles', 'data-print-hidden': '' }, [
      periodo.elemento
    ]),
    resultado
  ]);

  substituirConteudo(
    resultado,
    criarListState({ estado: 'carregando', mensagem: 'Carregando relatório mensal...' })
  );

  async function inicializar() {
    let opcoesAno;
    try {
      opcoesAno = opcoesDeAno(await listarAnosComRecebimentos());
    } catch (erro) {
      if (erro && erro.name === 'AbortError') return;
      resultado.setAttribute('aria-busy', 'false');
      substituirConteudo(
        resultado,
        criarListState({
          estado: 'erro',
          mensagem: 'Não foi possível carregar os anos disponíveis.',
          detalhe: erro && erro.message ? erro.message : null,
          aoTentarNovamente: () => inicializar()
        })
      );
      return;
    }

    const anos = opcoesAno.map((opcao) => Number(opcao.valor));
    periodo.definirOpcoesAno(opcoesAno);

    if (anos.length === 0) {
      botaoImprimir.hidden = true;
      resultado.setAttribute('aria-busy', 'false');
      substituirConteudo(
        resultado,
        criarListState({
          estado: 'vazio',
          mensagem: 'Nenhum recebimento registrado.',
          detalhe: 'Não há recebimentos de agricultores para gerar o relatório.'
        })
      );
      return;
    }

    const agora = new Date();
    const anoAtual = agora.getFullYear();
    const anoInicial = anos.includes(anoAtual) ? anoAtual : anos[0];
    const mesInicial = agora.getMonth() + 1;
    periodo.definirPeriodo(mesInicial, anoInicial);
    carregarRelatorio(mesInicial, anoInicial);
  }

  async function carregarRelatorio(mes, ano) {
    if (controlador) controlador.abort();
    controlador = new AbortController();
    const atual = ++sequencia;
    carregando = true;
    botaoImprimir.hidden = true;
    resultado.setAttribute('aria-busy', 'true');
    substituirConteudo(
      resultado,
      criarListState({ estado: 'carregando', mensagem: 'Carregando relatório mensal...' })
    );

    try {
      const relatorio = await buscarRelatorioNotasMensais(mes, ano, {
        signal: controlador.signal
      });
      if (atual !== sequencia) return;

      validarResposta(relatorio);
      if (relatorio.mes !== mes || relatorio.ano !== ano) {
        throw new Error('O período retornado pelo servidor não corresponde ao período solicitado.');
      }
      renderizarRelatorio(relatorio);
      botaoImprimir.hidden = relatorio.totalAgricultores === 0;
    } catch (erro) {
      if (erro && erro.name === 'AbortError') return;
      if (atual !== sequencia) return;

      substituirConteudo(
        resultado,
        criarListState({
          estado: 'erro',
          mensagem: 'Não foi possível carregar o relatório mensal.',
          detalhe: erro && erro.message ? erro.message : null,
          aoTentarNovamente: () => carregarRelatorio(mes, ano)
        })
      );
    } finally {
      if (atual === sequencia) {
        carregando = false;
        controlador = null;
        resultado.setAttribute('aria-busy', 'false');
      }
    }
  }

  function renderizarRelatorio(relatorio) {
    const agricultores = relatorio.agricultores;

    const identificacao = el('header', { class: 'notas-mensais__identificacao' }, [
      el('h2', { text: 'Relatório mensal de recebimentos de agricultores' }),
      el('p', {
        class: 'notas-mensais__referencia',
        text: `${nomeDoMes(relatorio.mes)} de ${relatorio.ano}`
      })
    ]);

    const secaoProdutos = el('section', { class: 'card notas-mensais__secao' }, [
      el('h2', { class: 'card__title', text: 'Consolidado por produto' })
    ]);
    if (relatorio.totaisPorProduto.length > 0) {
      secaoProdutos.appendChild(criarTabelaProdutos(relatorio));
    } else {
      secaoProdutos.appendChild(
        el('p', { class: 'notas-mensais__vazio', text: 'Nenhum produto recebido neste período.' })
      );
    }

    const secaoAgricultores = el('section', { class: 'notas-mensais__agricultores' }, [
      el('h2', { class: 'notas-mensais__titulo-secao', text: 'Detalhamento por agricultor' })
    ]);
    if (agricultores.length > 0) {
      agricultores.forEach((agricultor) => {
        secaoAgricultores.appendChild(criarCartaoAgricultor(agricultor));
      });
    } else {
      secaoAgricultores.appendChild(
        el('section', { class: 'card notas-mensais__vazio', role: 'status' }, [
          el('p', { class: 'notas-mensais__vazio-titulo', text: 'Nenhum recebimento neste período.' }),
          el('p', {
            text: `Não há recebimentos de agricultores em ${nomeDoMes(relatorio.mes)} de ${relatorio.ano}.`
          })
        ])
      );
    }

    const notaAutorizacao = agricultores.length > 0
      ? el('p', {
        class: 'notas-mensais__nota-autorizacao',
        text: 'A autorização registra a aprovação do saldo no sistema e não confirma a realização do pagamento bancário.'
      })
      : null;

    substituirConteudo(resultado, [
      identificacao,
      secaoProdutos,
      secaoAgricultores,
      notaAutorizacao
    ]);
  }

  function criarTabelaProdutos(relatorio) {
    const tabela = criarDataTable({
      colunas: [
        { chave: 'produto', rotulo: 'Produto' },
        {
          chave: 'quantidadeKg',
          rotulo: 'Quantidade total',
          alinhamento: 'fim',
          formatar: (linha) => formatarQuantidade(linha.quantidadeKg, { unidade: 'kg' })
        },
        {
          chave: 'precoUnitario',
          rotulo: 'Preço médio/kg',
          alinhamento: 'fim',
          formatar: (linha) => formatarBRL(linha.precoUnitario)
        },
        {
          chave: 'subtotal',
          rotulo: 'Valor total',
          alinhamento: 'fim',
          formatar: (linha) => formatarBRL(linha.subtotal)
        }
      ],
      linhas: relatorio.totaisPorProduto,
      carregando: false,
      vazio: 'Nenhum produto recebido neste período.'
    });

    const rodape = el('tfoot', {}, [
      el('tr', {}, [
        el('th', { scope: 'row', text: 'Total geral' }),
        el('td', { class: 'is-numeric', text: formatarQuantidade(relatorio.quantidadeTotalKg, { unidade: 'kg' }) }),
        el('td', { class: 'is-numeric', text: '—' }),
        el('td', { class: 'is-numeric', text: formatarBRL(relatorio.valorTotalGeral) })
      ])
    ]);
    tabela.elemento.querySelector('table').appendChild(rodape);
    tabela.elemento.classList.add('notas-mensais__tabela-produtos');
    return tabela.elemento;
  }

  function criarCartaoAgricultor(agricultor) {
    const situacao = agricultor.pago
      ? `Saldo autorizado${agricultor.dataPagamento ? ` em ${formatarData(agricultor.dataPagamento)}` : ''}`
      : 'Aguardando autorização do saldo';
    const itens = Array.isArray(agricultor.itens) ? agricultor.itens : [];
    const cabecalho = el('header', { class: 'notas-mensais__agricultor-cabecalho' }, [
      el('div', {}, [
        el('h3', { class: 'notas-mensais__nome-agricultor', text: agricultor.agricultorNome }),
        el('p', {
          class: 'notas-mensais__identificadores',
          text: `CPF ${agricultor.cpf || '—'} · DAP ${agricultor.numeroDap || '—'}`
        })
      ]),
      el('span', {
        class: `badge${agricultor.pago ? ' badge--success' : ''}`,
        text: situacao
      })
    ]);

    const tabela = el('table', { class: 'table notas-mensais__tabela-itens' }, [
      el('thead', {}, [
        el('tr', {}, [
          el('th', { scope: 'col', text: 'Produto' }),
          el('th', { scope: 'col', class: 'is-numeric', text: 'Quantidade' }),
          el('th', { scope: 'col', class: 'is-numeric', text: 'Preço/kg' }),
          el('th', { scope: 'col', class: 'is-numeric', text: 'Subtotal' })
        ])
      ]),
      el('tbody', {}, itens.map((item) => el('tr', {}, [
        el('td', { text: item.produto }),
        el('td', {
          class: 'is-numeric',
          text: formatarQuantidade(item.quantidadeKg, { unidade: 'kg' })
        }),
        el('td', { class: 'is-numeric', text: formatarBRL(item.precoUnitario) }),
        el('td', { class: 'is-numeric', text: formatarBRL(item.subtotal) })
      ]))),
      el('tfoot', {}, [
        el('tr', {}, [
          el('th', { scope: 'row', text: `Total (${agricultor.totalEntregas} entrega(s))` }),
          el('td', {
            class: 'is-numeric',
            text: formatarQuantidade(agricultor.quantidadeTotalKg, { unidade: 'kg' })
          }),
          el('td', { class: 'is-numeric', text: '—' }),
          el('td', { class: 'is-numeric', text: formatarBRL(agricultor.valorTotal) })
        ])
      ])
    ]);

    return el('article', { class: 'card notas-mensais__agricultor' }, [
      cabecalho,
      el('div', { class: 'table-wrapper notas-mensais__tabela-itens-wrap' }, [tabela])
    ]);
  }

  function imprimirRelatorio() {
    if (!carregando && !botaoImprimir.hidden) window.print();
  }

  inicializar();

  return raiz;
}

function validarResposta(relatorio) {
  if (!relatorio || typeof relatorio !== 'object'
      || !Number.isInteger(relatorio.mes)
      || !Number.isInteger(relatorio.ano)
      || !Array.isArray(relatorio.agricultores)
      || !Array.isArray(relatorio.totaisPorProduto)
      || !Number.isFinite(Number(relatorio.totalAgricultores))
      || !Number.isFinite(Number(relatorio.totalEntregas))
      || !Number.isFinite(Number(relatorio.quantidadeTotalKg))
      || !Number.isFinite(Number(relatorio.valorTotalGeral))) {
    throw new Error('A resposta do relatório tem formato inválido.');
  }

  for (const agricultor of relatorio.agricultores) {
    if (!agricultor || !Array.isArray(agricultor.itens)) {
      throw new Error('Os dados de um agricultor no relatório são inválidos.');
    }
  }
}
