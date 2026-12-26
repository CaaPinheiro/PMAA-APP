import { el, substituirConteudo } from '../../../shared/utils/dom.js';
import { criarPageHeader } from '../../../layout/page-header.js';
import { criarIndicatorCard } from '../../../shared/components/indicator-card.js';
import { criarDataTable } from '../../../shared/components/data-table.js';
import { criarListState } from '../../../shared/components/list-state.js';
import { MESES, nomeDoMes } from '../../../shared/utils/dates.js';
import { formatarQuantidade, textoOuTraco } from '../../../shared/utils/formatters.js';
import { buscarRelatorioDistribuicaoCestas } from './notas-mensais.service.js';

const ANO_MINIMO = 2000;
const ANO_MAXIMO = 2100;
const ORGAO = 'Prefeitura Municipal de Barcarena – PA · Secretaria Municipal de Assistência Social (SEMAS)';

export function renderizarNotasMensaisDistribuicao() {
  let sequencia = 0;
  let controlador = null;
  let carregando = false;

  const agora = new Date();
  const seletorMes = el('select', {
    id: 'notas-distribuicao-mes',
    class: 'field__control',
    required: true,
    onChange: periodoAlterado
  }, MESES.map((mes, indice) =>
    el('option', { value: String(indice + 1), text: mes })
  ));
  seletorMes.value = String(agora.getMonth() + 1);

  const seletorAno = el('select', {
    id: 'notas-distribuicao-ano',
    class: 'field__control',
    required: true,
    onChange: periodoAlterado
  }, Array.from({ length: ANO_MAXIMO - ANO_MINIMO + 1 }, (_, indice) => {
    const ano = String(ANO_MINIMO + indice);
    return el('option', { value: ano, text: ano });
  }));
  seletorAno.value = String(agora.getFullYear());

  const erroPeriodo = el('p', {
    class: 'field__error notas-distribuicao__erro-periodo',
    role: 'alert',
    hidden: true
  });
  const botaoGerar = el('button', {
    type: 'submit',
    class: 'btn btn--primary',
    text: 'Gerar relatório'
  });
  const formulario = el('form', { class: 'notas-distribuicao__periodo', novalidate: true }, [
    el('div', { class: 'field notas-distribuicao__campo' }, [
      el('label', { class: 'field__label', for: 'notas-distribuicao-mes', text: 'Mês' }),
      seletorMes
    ]),
    el('div', { class: 'field notas-distribuicao__campo' }, [
      el('label', { class: 'field__label', for: 'notas-distribuicao-ano', text: 'Ano' }),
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
    titulo: 'Notas Mensais de Distribuição',
    descricao: 'Consolidação mensal da distribuição de cestas aos beneficiários.',
    acoes: [botaoImprimir]
  });

  const resultado = el('section', {
    class: 'notas-distribuicao__resultado',
    'aria-live': 'polite',
    'aria-busy': 'true'
  });
  const raiz = el('div', { class: 'notas-distribuicao' }, [
    cabecalho,
    el('section', { class: 'card notas-distribuicao__controles', 'data-print-hidden': '' }, [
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
        class: 'notas-distribuicao__instrucao',
        role: 'status',
        text: 'Período alterado. Gere o relatório para consultar a distribuição de cestas.'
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
      const relatorio = await buscarRelatorioDistribuicaoCestas(mes, ano, {
        signal: controlador.signal
      });
      if (atual !== sequencia) return;

      validarResposta(relatorio);
      if (relatorio.mes !== mes || relatorio.ano !== ano) {
        throw new Error('O período retornado pelo servidor não corresponde ao período solicitado.');
      }

      renderizarRelatorio(relatorio);
      botaoImprimir.hidden = false;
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
    const identificacao = el('header', { class: 'notas-distribuicao__identificacao' }, [
      el('p', { class: 'notas-distribuicao__orgao', text: 'Integra PMAA · Programa Municipal de Aquisição de Alimentos' }),
      el('p', { class: 'notas-distribuicao__orgao', text: ORGAO }),
      el('h2', { text: 'Relatório mensal de distribuição de cestas' }),
      el('p', {
        class: 'notas-distribuicao__referencia',
        text: `${nomeDoMes(relatorio.mes)} de ${relatorio.ano}`
      })
    ]);

    const indicadores = el(
      'section',
      { class: 'notas-distribuicao__indicadores', 'aria-label': 'Resumo do período' },
      [
        criarIndicatorCard({
          rotulo: 'Entidades beneficiárias',
          valor: relatorio.totalBeneficiarios,
          formato: 'numero'
        }),
        criarIndicatorCard({
          rotulo: 'Entregas realizadas',
          valor: relatorio.totalEntregas,
          formato: 'numero'
        }),
        criarIndicatorCard({
          rotulo: 'Total de cestas',
          valor: relatorio.totalCestas,
          formato: 'numero'
        }),
        criarIndicatorCard({
          rotulo: 'Quantidade distribuída',
          valor: relatorio.quantidadeTotalKg,
          formato: 'quantidade',
          unidade: 'kg',
          destaque: true
        })
      ]
    );

    const secaoProdutos = el('section', { class: 'card notas-distribuicao__secao' }, [
      el('h2', { class: 'card__title', text: 'Consolidado por produto' })
    ]);
    if (relatorio.totaisPorProduto.length > 0) {
      secaoProdutos.appendChild(criarTabelaProdutos(relatorio));
    } else {
      secaoProdutos.appendChild(
        el('p', { class: 'notas-distribuicao__vazio', text: 'Nenhum produto distribuído neste período.' })
      );
    }

    const secaoBeneficiarios = el('section', { class: 'notas-distribuicao__beneficiarios' }, [
      el('h2', { class: 'notas-distribuicao__titulo-secao', text: 'Detalhamento por entidade beneficiária' })
    ]);
    if (relatorio.beneficiarios.length > 0) {
      relatorio.beneficiarios.forEach((beneficiario) => {
        secaoBeneficiarios.appendChild(criarCartaoBeneficiario(beneficiario));
      });
    } else {
      secaoBeneficiarios.appendChild(
        el('section', { class: 'card notas-distribuicao__vazio', role: 'status' }, [
          el('p', { class: 'notas-distribuicao__vazio-titulo', text: 'Nenhuma entrega registrada neste período.' }),
          el('p', {
            text: `Não há distribuição de cestas em ${nomeDoMes(relatorio.mes)} de ${relatorio.ano}.`
          })
        ])
      );
    }

    substituirConteudo(resultado, [
      identificacao,
      el('section', { class: 'notas-distribuicao__resumo' }, [
        el('h2', { class: 'notas-distribuicao__titulo-secao', text: 'Resumo do período' }),
        indicadores
      ]),
      secaoProdutos,
      secaoBeneficiarios
    ]);
  }

  function criarTabelaProdutos(relatorio) {
    const tabela = criarDataTable({
      colunas: [
        { chave: 'produto', rotulo: 'Produto' },
        {
          chave: 'quantidadeKg',
          rotulo: 'Quantidade total distribuída',
          alinhamento: 'fim',
          formatar: (linha) => formatarQuantidade(linha.quantidadeKg, { unidade: 'kg' })
        }
      ],
      linhas: relatorio.totaisPorProduto,
      carregando: false,
      vazio: 'Nenhum produto distribuído neste período.',
      larguraMinima: 520
    });

    const rodape = el('tfoot', {}, [
      el('tr', {}, [
        el('th', { scope: 'row', text: 'Total geral' }),
        el('td', {
          class: 'is-numeric',
          text: formatarQuantidade(relatorio.quantidadeTotalKg, { unidade: 'kg' })
        })
      ])
    ]);
    tabela.elemento.querySelector('table').appendChild(rodape);
    tabela.elemento.classList.add('notas-distribuicao__tabela-produtos');
    return tabela.elemento;
  }

  function criarCartaoBeneficiario(beneficiario) {
    const itens = Array.isArray(beneficiario.itens) ? beneficiario.itens : [];
    const cabecalho = el('header', { class: 'notas-distribuicao__beneficiario-cabecalho' }, [
      el('div', {}, [
        el('h3', {
          class: 'notas-distribuicao__nome-beneficiario',
          text: textoOuTraco(beneficiario.beneficiarioNome)
        }),
        el('p', {
          class: 'notas-distribuicao__responsavel',
          text: `Responsável: ${textoOuTraco(beneficiario.responsavel)}`
        })
      ]),
      el('div', { class: 'notas-distribuicao__totais-beneficiario' }, [
        el('span', { text: `${beneficiario.totalEntregas} entrega(s)` }),
        el('span', { text: `${beneficiario.totalCestas} cesta(s)` })
      ])
    ]);

    const tabela = criarDataTable({
      colunas: [
        { chave: 'produto', rotulo: 'Produto' },
        {
          chave: 'quantidadeKg',
          rotulo: 'Quantidade distribuída',
          alinhamento: 'fim',
          formatar: (linha) => formatarQuantidade(linha.quantidadeKg, { unidade: 'kg' })
        }
      ],
      linhas: itens,
      carregando: false,
      vazio: 'Nenhum produto registrado para esta entidade.',
      larguraMinima: 520
    });
    tabela.elemento.classList.add('notas-distribuicao__tabela-itens');

    const rodape = el('tfoot', {}, [
      el('tr', {}, [
        el('th', { scope: 'row', text: 'Total da entidade' }),
        el('td', {
          class: 'is-numeric',
          text: formatarQuantidade(beneficiario.quantidadeTotalKg, { unidade: 'kg' })
        })
      ])
    ]);
    tabela.elemento.querySelector('table').appendChild(rodape);

    return el('article', { class: 'card notas-distribuicao__beneficiario' }, [
      cabecalho,
      tabela.elemento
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
      || !Array.isArray(relatorio.beneficiarios)
      || !Array.isArray(relatorio.totaisPorProduto)
      || !Number.isFinite(Number(relatorio.totalBeneficiarios))
      || !Number.isFinite(Number(relatorio.totalEntregas))
      || !Number.isFinite(Number(relatorio.totalCestas))
      || !Number.isFinite(Number(relatorio.quantidadeTotalKg))) {
    throw new Error('A resposta do relatório tem formato inválido.');
  }

  for (const beneficiario of relatorio.beneficiarios) {
    if (!beneficiario
        || !Number.isFinite(Number(beneficiario.beneficiarioId))
        || typeof beneficiario.beneficiarioNome !== 'string'
        || typeof beneficiario.responsavel !== 'string'
        || !Array.isArray(beneficiario.itens)
        || !Number.isFinite(Number(beneficiario.totalEntregas))
        || !Number.isFinite(Number(beneficiario.totalCestas))
        || !Number.isFinite(Number(beneficiario.quantidadeTotalKg))) {
      throw new Error('Os dados de uma entidade beneficiária no relatório são inválidos.');
    }
    for (const item of beneficiario.itens) {
      if (!item || typeof item.produto !== 'string'
          || !Number.isFinite(Number(item.quantidadeKg))) {
        throw new Error('Os dados de um produto no detalhamento são inválidos.');
      }
    }
  }

  for (const item of relatorio.totaisPorProduto) {
    if (!item || typeof item.produto !== 'string'
        || !Number.isFinite(Number(item.quantidadeKg))) {
      throw new Error('Os totais de produtos no relatório são inválidos.');
    }
  }
}
