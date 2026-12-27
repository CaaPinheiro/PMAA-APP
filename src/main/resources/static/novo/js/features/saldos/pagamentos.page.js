import { el, substituirConteudo } from '../../shared/utils/dom.js';
import { criarPageHeader } from '../../layout/page-header.js';
import { criarFilterBar } from '../../shared/components/filter-bar.js';
import { criarDataTable } from '../../shared/components/data-table.js';
import { criarListState } from '../../shared/components/list-state.js';
import { criarActionMenu } from '../../shared/components/action-menu.js';
import { confirmarAcao } from '../../shared/components/confirm-dialog.js';
import { mostrarToast } from '../../shared/components/toast.js';
import { formatarBRL } from '../../shared/utils/money.js';
import { formatarDocumento, formatarQuantidade, textoOuTraco } from '../../shared/utils/formatters.js';
import { formatarData, nomeDoMes } from '../../shared/utils/dates.js';
import {
  listarPagamentos,
  listarAgricultoresSaldo,
  cancelarPagamento
} from './saldos.service.js';
import { abrirDetalhePagamento } from './pagamentos.detalhe.modal.js';

/** Página administrativa de autorizações de saldo (/pagamentos). */
export function renderizarPagamentos() {
  let agricultores = [];
  let pagamentos = [];
  let carregados = false;
  let carregando = false;
  let controlador = null;
  let sequencia = 0;
  let filtroAtual = '';
  const cancelamentosEmAndamento = new Set();

  const cabecalho = criarPageHeader({
    titulo: 'Pagamentos',
    descricao: 'Autorização de saldos registrada no sistema.'
  });

  const filtros = criarFilterBar({
    campos: [
      {
        nome: 'agricultorId',
        rotulo: 'Agricultor',
        tipo: 'select',
        opcoes: [],
        placeholder: 'Todos os agricultores'
      }
    ],
    rotuloAplicar: 'Filtrar',
    aoLimpar: () => {
      filtroAtual = '';
    },
    aoAplicar: (valores) => consultar(valores.agricultorId || '')
  });

  const tabela = criarDataTable({
    colunas: [
      {
        chave: 'dataPagamento',
        rotulo: 'Data da autorização',
        formatar: (pagamento) => formatarData(pagamento.dataPagamento)
      },
      {
        chave: 'agricultor',
        rotulo: 'Agricultor',
        formatar: (pagamento) => textoOuTraco(pagamento.agricultor && pagamento.agricultor.nome)
      },
      {
        chave: 'periodo',
        rotulo: 'Período',
        formatar: (pagamento) => `${nomeDoMes(pagamento.mesReferencia)} de ${pagamento.anoReferencia}`
      },
      {
        chave: 'totalEntregas',
        rotulo: 'Entregas',
        alinhamento: 'fim'
      },
      {
        chave: 'quantidadeTotalKg',
        rotulo: 'Quantidade total',
        alinhamento: 'fim',
        formatar: (pagamento) => formatarQuantidade(pagamento.quantidadeTotalKg, { unidade: 'kg' })
      },
      {
        chave: 'valorTotal',
        rotulo: 'Valor autorizado',
        alinhamento: 'fim',
        formatar: (pagamento) => formatarBRL(pagamento.valorTotal)
      },
      {
        chave: 'autorizadoPor',
        rotulo: 'Responsável',
        formatar: (pagamento) => textoOuTraco(pagamento.autorizadoPor && pagamento.autorizadoPor.nome)
      }
    ],
    linhas: [],
    carregando: true,
    vazio: 'Nenhuma autorização registrada.',
    larguraMinima: 980,
    rotuloCarregando: 'Carregando autorizações...',
    rotuloAcoes: 'Ações',
    acoes: (pagamento) => [
      criarActionMenu({
        acoes: [
          {
            rotulo: 'Visualizar demonstrativo',
            icone: 'visualizar',
            aoAcionar: () => abrirDetalhePagamento(pagamento.id)
          },
          {
            rotulo: 'Cancelar autorização',
            icone: 'excluir',
            perigo: true,
            aoAcionar: () => cancelar(pagamento)
          }
        ]
      }).elemento
    ]
  });

  const areaLista = el('section', { class: 'card pagamentos__lista' }, tabela.elemento);
  const observacao = el('p', {
    class: 'pagamentos__nota',
    text: 'A autorização registra a aprovação do saldo no sistema. O pagamento financeiro é realizado externamente.'
  });
  const raiz = el('div', { class: 'pagamentos' }, [
    cabecalho,
    el('section', { class: 'card pagamentos__controles' }, filtros.elemento),
    observacao,
    areaLista
  ]);

  carregarAgricultores();
  consultar('');
  return raiz;

  async function carregarAgricultores() {
    try {
      agricultores = await listarAgricultoresSaldo();
      if (!Array.isArray(agricultores)) {
        throw new Error('A resposta da lista de agricultores é inválida.');
      }

      const campo = filtros.elemento.querySelector('#filtro-agricultorId');
      if (!campo) return;
      campo.replaceChildren(
        el('option', { value: '', text: 'Todos os agricultores' }),
        ...agricultores.map((agricultor) => el('option', {
          value: String(agricultor.id),
          text: `${agricultor.nome}${agricultor.cpf ? ' — ' + formatarDocumento(agricultor.cpf) : ''}`
        }))
      );
    } catch (erro) {
      mostrarToast(
        erro && erro.message
          ? 'Não foi possível carregar os agricultores: ' + erro.message
          : 'Não foi possível carregar os agricultores.',
        { tipo: 'erro' }
      );
    }
  }

  async function consultar(agricultorId) {
    if (controlador) controlador.abort();
    controlador = new AbortController();
    const atual = ++sequencia;
    filtroAtual = agricultorId || '';
    carregando = true;
    carregados = false;

    tabela.atualizar({ carregando: true });
    substituirConteudo(areaLista, tabela.elemento);
    atualizarFiltroAtivo(filtroAtual);

    try {
      const resposta = await listarPagamentos({
        agricultorId: filtroAtual,
        signal: controlador.signal
      });
      if (atual !== sequencia) return;
      if (!Array.isArray(resposta)) {
        throw new Error('A resposta da lista de autorizações é inválida.');
      }

      pagamentos = resposta;
      carregados = true;
      const vazio = filtroAtual
        ? 'Nenhuma autorização encontrada para este agricultor.'
        : 'Nenhuma autorização registrada.';
      tabela.atualizar({
        linhas: pagamentos,
        carregando: false,
        vazio,
        detalheVazio: filtroAtual
          ? 'Escolha outro agricultor ou limpe o filtro.'
          : 'As autorizações aparecerão após a aprovação de saldos no sistema.'
      });
      substituirConteudo(areaLista, tabela.elemento);
    } catch (erro) {
      if (erro && erro.name === 'AbortError') return;
      if (atual !== sequencia) return;

      tabela.atualizar({ linhas: [], carregando: false });
      substituirConteudo(
        areaLista,
        criarListState({
          estado: 'erro',
          mensagem: 'Não foi possível carregar as autorizações.',
          detalhe: erro && erro.message ? erro.message : null,
          aoTentarNovamente: () => consultar(filtroAtual)
        })
      );
    } finally {
      if (atual === sequencia) {
        carregando = false;
        controlador = null;
      }
    }
  }

  function atualizarFiltroAtivo(agricultorId) {
    if (!agricultorId) {
      filtros.definirAtivos([]);
      return;
    }

    const agricultor = agricultores.find((item) => String(item.id) === String(agricultorId));
    filtros.definirAtivos([
      {
        rotulo: agricultor ? agricultor.nome : 'Agricultor selecionado',
        aoRemover: () => {
          filtros.limpar();
          consultar('');
        }
      }
    ]);
  }

  async function cancelar(pagamento) {
    if (!pagamento || cancelamentosEmAndamento.has(String(pagamento.id))) return;
    const chave = String(pagamento.id);
    cancelamentosEmAndamento.add(chave);

    try {
      const agricultor = textoOuTraco(pagamento.agricultor && pagamento.agricultor.nome);
      const periodo = `${nomeDoMes(pagamento.mesReferencia)} de ${pagamento.anoReferencia}`;
      const confirmado = await confirmarAcao({
        titulo: 'Cancelar autorização',
        mensagem: `Cancelar a autorização de ${agricultor} para ${periodo}?`,
        detalhe: 'O cancelamento remove o registro de autorização e reabre o período para novas operações. Não representa nem desfaz uma operação bancária.',
        rotuloConfirmar: 'Cancelar autorização',
        aoConfirmar: async () => {
          try {
            await cancelarPagamento(pagamento.id);
          } catch (erro) {
            if (erro && (erro.status === 404 || erro.status === 409)) {
              await consultar(filtroAtual);
            }
            throw new Error(mensagemErroCancelamento(erro));
          }
        }
      });

      if (!confirmado) return;

      pagamentos = pagamentos.filter((item) => String(item.id) !== chave);
      tabela.atualizar({ linhas: pagamentos });
      mostrarToast('Autorização cancelada. O período foi reaberto no sistema.');
      await consultar(filtroAtual);
    } finally {
      cancelamentosEmAndamento.delete(chave);
    }
  }

  function mensagemErroCancelamento(erro) {
    if (!erro || !Number.isInteger(erro.status)) {
      return erro && erro.message ? erro.message : 'Não foi possível cancelar a autorização.';
    }
    if (erro.status === 403) return 'Acesso negado para cancelar esta autorização.';
    if (erro.status === 404) {
      return erro.message && erro.message !== 'Erro 404'
        ? erro.message
        : 'A autorização não foi encontrada. A listagem foi atualizada.';
    }
    if (erro.status === 409) {
      return erro.message && erro.message !== 'Erro 409'
        ? erro.message
        : 'Houve um conflito; o estado das autorizações pode ter mudado. A listagem foi atualizada.';
    }
    if (erro.status === 400) return erro.message || 'Não foi possível cancelar esta autorização.';
    return erro.message || 'Não foi possível cancelar a autorização.';
  }
}
