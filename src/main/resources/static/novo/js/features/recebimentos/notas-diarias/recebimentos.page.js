import { el, substituirConteudo } from '../../../shared/utils/dom.js';
import { criarPageHeader } from '../../../layout/page-header.js';
import { criarSearchField } from '../../../shared/components/search-field.js';
import { criarDataTable } from '../../../shared/components/data-table.js';
import { criarPagination } from '../../../shared/components/pagination.js';
import { criarListState } from '../../../shared/components/list-state.js';
import { criarActionMenu } from '../../../shared/components/action-menu.js';
import { confirmarAcao } from '../../../shared/components/confirm-dialog.js';
import { mostrarToast } from '../../../shared/components/toast.js';
import { formatarData, opcoesDeAno } from '../../../shared/utils/dates.js';
import { icone } from '../../../layout/icons.js';
import { getCurrentUser } from '../../../core/auth.js';
import { criarPeriodo } from '../../dashboard/dashboard.periodo.js';
import { listarAnosComRecebimentos } from '../../../shared/services/relatorios.service.js';
import {
  calcularTotalCentavos,
  calcularTotalQuantidadeKg,
  formatarCentavosBRL,
  formatarTotalQuantidadeKg
} from './recebimentos.calculos.js';
import {
  TAMANHO_PAGINA,
  listarRecebimentos,
  excluirRecebimento,
  listarTodosAgricultores,
  listarProdutosAtivos
} from './recebimentos.service.js';
import { abrirFormularioRecebimento } from './recebimentos.form.js';
import { abrirDetalheRecebimento } from './recebimentos.detalhe.js';

export function renderizarRecebimentos(contexto) {
  const agora = new Date();

  const estado = {
    q: '',
    mes: agora.getMonth() + 1,
    ano: agora.getFullYear(),
    page: 0,
    size: TAMANHO_PAGINA,
    sort: 'dataEntrega',
    direction: 'desc',
    ultimoTamanho: 0
  };

  let sequencia = 0;
  let controlador = null;

  let agricultoresPromise = null;
  let produtosPromise = null;

  const periodo = criarPeriodo({
    idPrefixo: 'recebimentos-periodo',
    rotulo: 'Período dos recebimentos',
    opcoesAno: [],
    aoAplicar: ({ mes, ano }) => {
      estado.mes = mes;
      estado.ano = ano;
      estado.page = 0;
      carregar();
    }
  });

  const busca = criarSearchField({
    rotulo: 'Pesquisar recebimentos',
    placeholder: 'Buscar por agricultor, CPF, DAP ou recebedor',
    aoBuscar: (texto) => {
      estado.q = texto;
      estado.page = 0;
      carregar();
    }
  });

  const botaoNova = el('button', {
    type: 'button',
    class: 'btn btn--primary',
    onClick: abrirNova
  }, [
    el('span', { class: 'icone', html: icone('add'), 'aria-hidden': 'true' }),
    el('span', { text: 'Adicionar nota' })
  ]);

  const cabecalho = criarPageHeader({
    titulo: 'Notas diárias',
    descricao: 'Registro dos produtos entregues pelos agricultores.',
    acoes: [periodo.elemento, botaoNova]
  });

  const colunas = [
    {
      chave: 'agricultorNome',
      rotulo: 'Agricultor',
      ordenavel: true,
      formatar: (linha) => {
        const nome = linha.agricultor && linha.agricultor.nome ? linha.agricultor.nome : '—';
        return el('span', { class: 'recebimentos__agricultor-nome', title: nome, text: nome });
      }
    },
    {
      chave: 'dataEntrega',
      rotulo: 'Data de entrega',
      ordenavel: true,
      formatar: (linha) => formatarData(linha.dataEntrega)
    },
    {
      chave: 'totalKg',
      rotulo: 'Total (kg)',
      alinhamento: 'fim',
      formatar: (linha) => {
        const resumo = resumoTotais(linha);
        return resumo.temItens ? resumo.kgFormatado : '—';
      }
    },
    {
      chave: 'valorTotal',
      rotulo: 'Valor total',
      alinhamento: 'fim',
      formatar: (linha) => {
        const resumo = resumoTotais(linha);
        return resumo.temItens ? formatarCentavosBRL(resumo.valorCentavos) : '—';
      }
    },
    {
      chave: 'registradoPorNome',
      rotulo: 'Recebido por',
      ordenavel: true,
      formatar: (linha) => (linha.registradoPor ? linha.registradoPor.nome : '—')
    }
  ];

  const tabela = criarDataTable({
    colunas,
    linhas: [],
    carregando: true,
    vazio: 'Nenhum recebimento encontrado.',
    larguraMinima: 900,
    ordenacao: { campo: estado.sort, direcao: estado.direction },
    aoOrdenar,
    rotuloAcoes: 'Ações',
    rotuloCarregando: 'Carregando recebimentos...',
    acoes: (linha) => [
      criarActionMenu({
        acoes: [
          {
            rotulo: 'Visualizar',
            icone: 'visualizar',
            aoAcionar: () => abrirDetalheRecebimento(linha)
          },
          {
            rotulo: 'Excluir',
            icone: 'excluir',
            perigo: true,
            aoAcionar: () => remover(linha)
          }
        ]
      }).elemento
    ]
  });

  const paginacao = criarPagination({
    pagina: 0,
    totalPaginas: 0,
    totalElementos: 0,
    tamanho: estado.size,
    aoMudar: (numero) => {
      estado.page = numero;
      carregar();
    }
  });

  const paginacaoWrap = el('div', { class: 'recebimentos__paginacao' }, [paginacao.elemento]);
  const areaLista = el('div', { class: 'recebimentos__lista' }, [tabela.elemento, paginacaoWrap]);

  const raiz = el('div', { class: 'recebimentos' }, [
    cabecalho,
    el('section', { class: 'card recebimentos__controles' }, [
      el('div', { class: 'recebimentos__busca' }, [busca.elemento])
    ]),
    el('section', { class: 'card' }, [areaLista])
  ]);

  function montarLista() {
    substituirConteudo(areaLista, [tabela.elemento, paginacaoWrap]);
  }

  function resumoTotais(linha) {
    const itens = Array.isArray(linha.itens) ? linha.itens : [];
    return {
      kg: calcularTotalQuantidadeKg(itens.map((item) => item.quantidadeKg)),
      kgFormatado: formatarTotalQuantidadeKg(itens.map((item) => item.quantidadeKg)),
      valorCentavos: calcularTotalCentavos(itens.map((item) => ({
        quantidadeKg: item.quantidadeKg,
        precoPraticado: item.precoPraticado
      }))),
      temItens: itens.length > 0
    };
  }

  function temFiltros() {
    return Boolean(estado.q);
  }

  function aoOrdenar(campo) {
    if (estado.sort === campo) {
      estado.direction = estado.direction === 'asc' ? 'desc' : 'asc';
    } else {
      estado.sort = campo;
      estado.direction = 'asc';
    }
    estado.page = 0;
    carregar();
  }

  async function carregar() {
    if (controlador) controlador.abort();
    controlador = new AbortController();
    const atual = ++sequencia;

    tabela.atualizar({ carregando: true });
    montarLista();

    try {
      const pagina = await listarRecebimentos({
        mes: estado.mes,
        ano: estado.ano,
        q: estado.q,
        page: estado.page,
        size: estado.size,
        sort: estado.sort,
        direction: estado.direction,
        signal: controlador.signal
      });

      if (atual !== sequencia) return;

      const linhas = Array.isArray(pagina.content) ? pagina.content : [];
      estado.page = pagina.page;
      estado.size = pagina.size;
      estado.ultimoTamanho = linhas.length;

      tabela.atualizar({
        linhas,
        carregando: false,
        ordenacao: { campo: estado.sort, direcao: estado.direction },
        vazio: 'Nenhum recebimento encontrado.',
        detalheVazio: temFiltros()
          ? 'Ajuste a busca ou o período selecionado.'
          : 'Nenhum registro para o período selecionado.'
      });
      paginacao.atualizar({
        pagina: pagina.page,
        totalPaginas: pagina.totalPages,
        totalElementos: pagina.totalElements,
        tamanho: pagina.size
      });
      montarLista();
    } catch (erro) {
      if (erro && erro.name === 'AbortError') return;
      if (atual !== sequencia) return;

      substituirConteudo(
        areaLista,
        criarListState({
          estado: 'erro',
          mensagem: 'Não foi possível carregar os recebimentos.',
          detalhe: erro && erro.message ? erro.message : null,
          aoTentarNovamente: carregar
        })
      );
    }
  }

  function carregarAgricultores() {
    if (!agricultoresPromise) {
      agricultoresPromise = listarTodosAgricultores().catch((erro) => {
        agricultoresPromise = null;
        throw erro;
      });
    }
    return agricultoresPromise;
  }

  function carregarProdutos() {
    if (!produtosPromise) {
      produtosPromise = listarProdutosAtivos().catch((erro) => {
        produtosPromise = null;
        throw erro;
      });
    }
    return produtosPromise;
  }

  async function abrirNova() {
    try {
      const [agricultores, produtos] = await Promise.all([
        carregarAgricultores(),
        carregarProdutos()
      ]);

      abrirFormularioRecebimento({
        agricultores,
        produtos,
        usuario: getCurrentUser(),
        aoSalvo: (criado) => {
          const responsavel = criado && criado.registradoPor && criado.registradoPor.nome;
          mostrarToast(responsavel
            ? `Recebimento registrado por ${responsavel}.`
            : 'Recebimento registrado.');
          abrirDetalheRecebimento(criado);
          carregar();
        }
      });
    } catch (erro) {
      mostrarToast(
        erro && erro.message
          ? erro.message
          : 'Não foi possível carregar os dados do formulário.',
        { tipo: 'erro' }
      );
    }
  }

  async function remover(linha) {
    const nome = linha.agricultor && linha.agricultor.nome ? linha.agricultor.nome : 'agricultor';
    const data = formatarData(linha.dataEntrega);

    const confirmado = await confirmarAcao({
      titulo: 'Excluir recebimento',
      mensagem: `Excluir o recebimento de "${nome}" em ${data}?`,
      detalhe: 'A operação não pode ser desfeita.',
      aoConfirmar: () => excluirRecebimento(linha.id)
    });

    if (!confirmado) return;

    mostrarToast('Recebimento excluído.');
    if (estado.ultimoTamanho <= 1 && estado.page > 0) {
      estado.page -= 1;
    }
    carregar();
  }

  async function inicializar() {
    let opcoesAno;
    try {
      opcoesAno = opcoesDeAno(await listarAnosComRecebimentos());
    } catch (erro) {
      if (erro && erro.name === 'AbortError') return;
      substituirConteudo(
        areaLista,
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
    const inicial = resolverPeriodoInicial(contexto && contexto.consulta, anos);
    if (inicial) {
      estado.mes = inicial.mes;
      estado.ano = inicial.ano;
      periodo.definirPeriodo(inicial.mes, inicial.ano);
    }
    carregar();
  }

  queueMicrotask(() => inicializar());

  return raiz;
}

function resolverPeriodoInicial(consulta, anos) {
  const mes = Number(consulta && consulta.get('mes'));
  const ano = Number(consulta && consulta.get('ano'));
  const agora = new Date();
  const anoAtual = agora.getFullYear();

  if (Number.isInteger(mes) && mes >= 1 && mes <= 12
      && Number.isInteger(ano) && anos.includes(ano)) {
    return { mes, ano };
  }

  const anoPadrao = anos.includes(anoAtual) ? anoAtual : anos[0];
  if (!anoPadrao) return null;
  return { mes: agora.getMonth() + 1, ano: anoPadrao };
}
