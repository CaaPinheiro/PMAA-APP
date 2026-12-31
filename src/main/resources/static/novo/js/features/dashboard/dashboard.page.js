import { el, substituirConteudo } from '../../shared/utils/dom.js';
import { criarPageHeader } from '../../layout/page-header.js';
import { criarIndicatorCard } from '../../shared/components/indicator-card.js';
import { criarDataTable } from '../../shared/components/data-table.js';
import { criarListState } from '../../shared/components/list-state.js';
import { formatarQuantidade } from '../../shared/utils/formatters.js';
import { formatarData, nomeDoMes, opcoesDeAno } from '../../shared/utils/dates.js';
import { urlPara } from '../../core/router.js';
import { icone } from '../../layout/icons.js';
import { criarPeriodo } from './dashboard.periodo.js';
import { buscarResumo, listarAnosDashboard } from './dashboard.service.js';

const MENSAGEM_ERRO_GERAL = 'Não foi possível carregar o Dashboard.';
const MENSAGEM_INDISPONIVEL = 'Informação indisponível para o período.';


export function renderizarDashboard() {
  let sequencia = 0;
  let controlador = null;
  let ultimoPedido = { mes: null, ano: null };
  let periodoAtual = null;
  let dadosAtuais = null;

  const periodo = criarPeriodo({
    opcoesAno: [],
    aoAplicar: ({ mes, ano }) => carregar({ mes, ano })
  });

  const botaoImprimir = el('button', {
    type: 'button',
    class: 'btn btn--primary dashboard-imprimir',
    'aria-label': 'Imprimir visão geral',
    title: 'Imprimir',
    onClick: () => window.print()
  }, [
    el('span', { class: 'icone', html: icone('imprimir'), 'aria-hidden': 'true' })
  ]);

  const cabecalho = criarPageHeader({
    titulo: 'Visão geral',
    descricao: 'Carregando período...',
    acoes: [periodo.elemento, botaoImprimir]
  });
  const descricao = cabecalho.querySelector('.page-description');

  const status = el('p', {
    class: 'dashboard-status',
    role: 'status',
    'aria-live': 'polite',
    'aria-atomic': 'true',
    text: 'Carregando indicadores...'
  });

  const avisoIndisponiveis = el('p', {
    class: 'dashboard-aviso',
    role: 'status',
    hidden: true
  });

  const gridIndicadores = el(
    'section',
    { class: 'dashboard-indicadores', 'aria-label': 'Indicadores do período' },
    criarCards()
  );

  const entregues = criarTabela({
    titulo: 'Últimas cestas entregues',
    rotuloColuna: 'Beneficiário',
    rotuloAcao: 'Ver mais entregas do período',
    caminhoNotas: '/entregas/notas-diarias',
    rotuloCarregando: 'Carregando entregas...',
    mensagemVazia: 'Nenhum produto entregue no período.'
  });

  const recebidos = criarTabela({
    titulo: 'Últimos produtos recebidos',
    rotuloColuna: 'Agricultor',
    rotuloAcao: 'Ver mais recebimentos do período',
    caminhoNotas: '/recebimentos/notas-diarias',
    rotuloCarregando: 'Carregando recebimentos...',
    mensagemVazia: 'Nenhum produto recebido no período.'
  });

  const tabelas = el('div', { class: 'dashboard-tabelas' }, [
    entregues.cartao,
    recebidos.cartao
  ]);

  const erroGeral = el('section', { class: 'card dashboard-erro', hidden: true });

  const resultados = el(
    'div',
    { class: 'dashboard-resultados', 'aria-busy': 'true' },
    [status, avisoIndisponiveis, gridIndicadores, tabelas]
  );

  const raiz = el('div', { class: 'dashboard' }, [cabecalho, erroGeral, resultados]);

  function criarCards(resumo = null) {
    return [
      criarIndicatorCard({
        rotulo: 'Valor recebido',
        valor: valorDoResumo(resumo, 'valorRecebidoMes'),
        descricao: 'Valor total dos produtos recebidos no período',
        destaque: true,
        formato: 'moeda'
      }),
      criarIndicatorCard({
        rotulo: 'Produtos entregues',
        valor: valorDoResumo(resumo, 'quantidadeDistribuidaKgMes'),
        descricao: 'Peso total dos produtos entregues no período',
        formato: 'quantidade',
        unidade: 'kg'
      }),
      criarIndicatorCard({
        rotulo: 'Agricultores participantes',
        valor: valorDoResumo(resumo, 'agricultoresParticipantes'),
        descricao: 'Agricultores com entregas no período',
        formato: 'numero'
      }),
      criarIndicatorCard({
        rotulo: 'Beneficiários atendidos',
        valor: valorDoResumo(resumo, 'beneficiariosAtendidos'),
        descricao: 'Entidades atendidas no período',
        formato: 'numero'
      })
    ];
  }

  function criarTabela({
    titulo,
    rotuloColuna,
    rotuloAcao,
    caminhoNotas,
    rotuloCarregando,
    mensagemVazia
  }) {
    const tabela = criarDataTable({
      colunas: [
        { chave: 'nome', rotulo: rotuloColuna },
        {
          chave: 'kg',
          rotulo: 'KG',
          alinhamento: 'fim',
          formatar: (linha) => formatarQuantidade(linha.kg, { unidade: 'kg' })
        },
        {
          chave: 'data',
          rotulo: 'Data',
          formatar: (linha) => formatarData(linha.data)
        }
      ],
      rotuloCarregando,
      vazio: mensagemVazia,
      carregando: true
    });

    const botaoVerMais = el('a', {
      class: 'btn btn--primary',
      href: urlNotas(caminhoNotas),
      'data-nav': '',
      'aria-label': rotuloAcao,
      text: 'Ver mais'
    });

    return {
      tabela,
      atualizarLink: () => {
        botaoVerMais.href = urlNotas(caminhoNotas);
      },
      cartao: el('section', { class: 'card dashboard-tabela' }, [
        el('h2', { class: 'card__title', text: titulo }),
        tabela.elemento,
        el('div', { class: 'dashboard-tabela__acoes', 'data-print-hidden': '' }, [botaoVerMais])
      ])
    };
  }

  function urlNotas(caminho) {
    const parametros = new URLSearchParams();
    if (periodoAtual) {
      parametros.set('mes', String(periodoAtual.mes));
      parametros.set('ano', String(periodoAtual.ano));
    }

    const consulta = parametros.toString();
    return urlPara(caminho + (consulta ? '?' + consulta : ''));
  }

  function definirCarregando(ativo) {
    if (ativo) {
      status.textContent = dadosAtuais
        ? 'Atualizando indicadores...'
        : 'Carregando indicadores...';
    }

    status.hidden = !ativo;
    resultados.setAttribute('aria-busy', String(ativo));

    if (ativo && !dadosAtuais) {
      entregues.tabela.atualizar({ carregando: true });
      recebidos.tabela.atualizar({ carregando: true });
    }
  }

  function aplicarResumo(resumo) {
    const mes = Number(resumo && resumo.mes);
    const ano = Number(resumo && resumo.ano);
    const periodoValido = Number.isInteger(mes) && mes >= 1 && mes <= 12
      && Number.isInteger(ano) && ano >= 2000 && ano <= 2100;

    if (!periodoValido) {
      return false;
    }

    dadosAtuais = resumo;
    periodoAtual = { mes, ano };
    periodo.definirPeriodo(mes, ano);
    entregues.atualizarLink();
    recebidos.atualizarLink();
    if (descricao) {
      descricao.textContent = 'Indicadores de ' + nomeDoMes(mes) + ' de ' + ano + '.';
    }

    substituirConteudo(gridIndicadores, criarCards(resumo));
    aplicarLinhas(entregues.tabela, resumo && resumo.ultimosEntregues,
      'Nenhum produto entregue no período.');
    aplicarLinhas(recebidos.tabela, resumo && resumo.ultimosRecebidos,
      'Nenhum produto recebido no período.');

    const indisponiveis = resumo && Array.isArray(resumo.informacoesIndisponiveis)
      ? resumo.informacoesIndisponiveis
      : [];

    avisoIndisponiveis.hidden = indisponiveis.length === 0;
    avisoIndisponiveis.textContent = indisponiveis.length > 0
      ? 'Alguns indicadores não puderam ser calculados e aparecem como indisponíveis.'
      : '';

    return true;
  }

  function aplicarLinhas(tabela, linhas, mensagemVazia) {
    const disponivel = Array.isArray(linhas);
    tabela.atualizar({
      carregando: false,
      linhas: disponivel ? linhas : [],
      vazio: disponivel ? mensagemVazia : MENSAGEM_INDISPONIVEL
    });
  }

  function mostrarErroGeral() {
    resultados.hidden = true;
    erroGeral.hidden = false;

    substituirConteudo(erroGeral, criarListState({
      estado: 'erro',
      mensagem: MENSAGEM_ERRO_GERAL,
      aoTentarNovamente: () => carregar(ultimoPedido)
    }));

    if (!periodoAtual && descricao) {
      descricao.textContent = 'Período indisponível.';
    }
  }

  async function carregar({ mes = null, ano = null } = {}) {
    const id = ++sequencia;
    ultimoPedido = { mes, ano };

    if (controlador) controlador.abort();
    controlador = new AbortController();
    const { signal } = controlador;

    periodo.definirErro(null);
    erroGeral.hidden = true;
    resultados.hidden = false;
    definirCarregando(true);

    try {
      const resumo = await buscarResumo({ mes, ano, signal });

      if (id !== sequencia || signal.aborted || !raiz.isConnected) return;

      const aplicado = aplicarResumo(resumo);
      definirCarregando(false);

      if (!aplicado) {
        if (descricao) descricao.textContent = 'Período indisponível.';
        periodo.definirErro('Não foi possível identificar um período válido. Tente novamente.');
        mostrarErroGeral();
      }
    } catch (falha) {
      if (falha && falha.name === 'AbortError') return;
      if (id !== sequencia || !raiz.isConnected) return;

      definirCarregando(false);

      // O api-client já encerra a sessão e redireciona em 401.
      if (falha && falha.status === 401) return;

      if (falha && falha.name === 'PeriodoIncompletoError') {
        periodo.definirErro(falha.message);
        return;
      }

      if (falha && falha.status === 400) {
        periodo.definirErro(falha.message || 'Período inválido.');
        if (!dadosAtuais) {
          entregues.tabela.atualizar({ carregando: false, linhas: [], vazio: MENSAGEM_INDISPONIVEL });
          recebidos.tabela.atualizar({ carregando: false, linhas: [], vazio: MENSAGEM_INDISPONIVEL });
          if (descricao) descricao.textContent = 'Período indisponível.';
        }
        return;
      }

      mostrarErroGeral();
    }
  }

  async function inicializar() {
    try {
      periodo.definirOpcoesAno(opcoesDeAno(await listarAnosDashboard()));
    } catch (falha) {
      if (falha && falha.name === 'AbortError') return;
    }
    carregar();
  }

  queueMicrotask(() => inicializar());

  return raiz;
}

function valorDoResumo(resumo, campo) {
  return resumo ? resumo[campo] : null;
}
