import { el, substituirConteudo } from '../../../shared/utils/dom.js';
import { criarPageHeader } from '../../../layout/page-header.js';
import { criarIndicatorCard } from '../../../shared/components/indicator-card.js';
import { criarDataTable } from '../../../shared/components/data-table.js';
import { criarListState } from '../../../shared/components/list-state.js';
import { formatarBRL } from '../../../shared/utils/money.js';
import { formatarData, MESES, nomeDoMes } from '../../../shared/utils/dates.js';
import { formatarQuantidade } from '../../../shared/utils/formatters.js';
import { buscarRelatorioNotasMensais } from './notas-mensais.service.js';

const ANO_MINIMO = 2000;
const ANO_MAXIMO = 2100;
const ORGAO = 'Prefeitura Municipal de Barcarena – PA · Secretaria Municipal de Assistência Social (SEMAS)';

export function renderizarNotasMensais() {
  let sequencia = 0;
  let controlador = null;
  let carregando = false;

  const agora = new Date();
  const seletorMes = el(
    'select',
    {
      id: 'notas-mensais-mes',
      class: 'field__control',
      required: true,
      onChange: periodoAlterado
    },
    MESES.map((mes, indice) => el('option', { value: String(indice + 1), text: mes }))
  );
  seletorMes.value = String(agora.getMonth() + 1);

  const seletorAno = el(
    'select',
    {
      id: 'notas-mensais-ano',
      class: 'field__control',
      required: true,
      onChange: periodoAlterado
    },
    Array.from({ length: ANO_MAXIMO - ANO_MINIMO + 1 }, (_, indice) => {
      const ano = String(ANO_MINIMO + indice);
      return el('option', { value: ano, text: ano });
    })
  );
  seletorAno.value = String(agora.getFullYear());

  const erroPeriodo = el('p', {
    class: 'field__error notas-mensais__erro-periodo',
    role: 'alert',
    hidden: true
  });
  const botaoGerar = el('button', {
    type: 'submit',
    class: 'btn btn--primary',
    text: 'Gerar relatório'
  });
  const formulario = el('form', { class: 'notas-mensais__periodo', novalidate: true }, [
    el('div', { class: 'field notas-mensais__campo' }, [
      el('label', { class: 'field__label', for: 'notas-mensais-mes', text: 'Mês' }),
      seletorMes
    ]),
    el('div', { class: 'field notas-mensais__campo' }, [
      el('label', { class: 'field__label', for: 'notas-mensais-ano', text: 'Ano' }),
      seletorAno
    ]),
    botaoGerar,
    erroPeriodo
  ]);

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
      formulario
    ]),
    resultado
  ]);

  formulario.addEventListener('submit', (evento) => {
    evento.preventDefault();
    limparErroPeriodo();

    const periodo = validarPeriodo(seletorMes.value, seletorAno.value);
    if (!periodo) {
      mostrarErroPeriodo();
      return;
    }

    carregarRelatorio(periodo.mes, periodo.ano);
  });

  function limparErroPeriodo() {
    erroPeriodo.hidden = true;
    erroPeriodo.textContent = '';
    seletorMes.removeAttribute('aria-invalid');
    seletorAno.removeAttribute('aria-invalid');
  }

  function mostrarErroPeriodo() {
    erroPeriodo.textContent = `Selecione um mês e um ano entre ${ANO_MINIMO} e ${ANO_MAXIMO}.`;
    erroPeriodo.hidden = false;
    seletorMes.setAttribute('aria-invalid', 'true');
    seletorAno.setAttribute('aria-invalid', 'true');
    botaoImprimir.hidden = true;
    resultado.setAttribute('aria-busy', 'false');
    substituirConteudo(
      resultado,
      criarListState({
        estado: 'erro',
        mensagem: 'Período inválido.',
        detalhe: erroPeriodo.textContent
      })
    );
  }

  function periodoAlterado() {
    limparErroPeriodo();
    sequencia += 1;
    if (controlador) controlador.abort();
    controlador = null;
    carregando = false;
    botaoGerar.disabled = false;
    botaoImprimir.hidden = true;
    resultado.setAttribute('aria-busy', 'false');
    substituirConteudo(
      resultado,
      el('p', {
        class: 'notas-mensais__instrucao',
        role: 'status',
        text: 'Período alterado. Gere o relatório para consultar os recebimentos.'
      })
    );
  }

  async function carregarRelatorio(mes, ano) {
    if (controlador) controlador.abort();
    controlador = new AbortController();
    const atual = ++sequencia;
    carregando = true;
    botaoGerar.disabled = true;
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
        botaoGerar.disabled = false;
        resultado.setAttribute('aria-busy', 'false');
      }
    }
  }

  function renderizarRelatorio(relatorio) {
    const agricultores = relatorio.agricultores;

    const identificacao = el('header', { class: 'notas-mensais__identificacao' }, [
      el('p', { class: 'notas-mensais__orgao', text: 'Integra PMAA · Programa Municipal de Aquisição de Alimentos' }),
      el('p', { class: 'notas-mensais__orgao', text: ORGAO }),
      el('h2', { text: 'Relatório mensal de recebimentos de agricultores' }),
      el('p', {
        class: 'notas-mensais__referencia',
        text: `${nomeDoMes(relatorio.mes)} de ${relatorio.ano}`
      })
    ]);

    const indicadores = el(
      'section',
      { class: 'notas-mensais__indicadores', 'aria-label': 'Resumo do período' },
      [
        criarIndicatorCard({
          rotulo: 'Agricultores',
          valor: relatorio.totalAgricultores,
          formato: 'numero'
        }),
        criarIndicatorCard({
          rotulo: 'Entregas',
          valor: relatorio.totalEntregas,
          formato: 'numero'
        }),
        criarIndicatorCard({
          rotulo: 'Quantidade recebida',
          valor: relatorio.quantidadeTotalKg,
          formato: 'quantidade',
          unidade: 'kg'
        }),
        criarIndicatorCard({
          rotulo: 'Valor total',
          valor: relatorio.valorTotalGeral,
          formato: 'moeda',
          destaque: true
        })
      ]
    );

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
      el('section', { class: 'notas-mensais__resumo' }, [
        el('h2', { class: 'notas-mensais__titulo-secao', text: 'Resumo do período' }),
        indicadores
      ]),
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

  const periodoInicial = validarPeriodo(seletorMes.value, seletorAno.value);
  if (periodoInicial) carregarRelatorio(periodoInicial.mes, periodoInicial.ano);

  return raiz;
}

function validarPeriodo(mesValor, anoValor) {
  const mes = Number(mesValor);
  const ano = Number(anoValor);
  if (!Number.isInteger(mes) || mes < 1 || mes > 12) return null;
  if (!Number.isInteger(ano) || ano < ANO_MINIMO || ano > ANO_MAXIMO) return null;
  return { mes, ano };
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
