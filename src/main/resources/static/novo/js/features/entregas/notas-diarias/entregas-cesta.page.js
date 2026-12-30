import { el, substituirConteudo } from '../../../shared/utils/dom.js';
import { criarPageHeader } from '../../../layout/page-header.js';
import { criarDataTable } from '../../../shared/components/data-table.js';
import { criarSearchField } from '../../../shared/components/search-field.js';
import { criarPagination } from '../../../shared/components/pagination.js';
import { criarListState } from '../../../shared/components/list-state.js';
import { criarActionMenu } from '../../../shared/components/action-menu.js';
import { confirmarAcao } from '../../../shared/components/confirm-dialog.js';
import { mostrarToast } from '../../../shared/components/toast.js';
import { icone } from '../../../layout/icons.js';
import { formatarData } from '../../../shared/utils/dates.js';
import { formatarQuantidade, textoOuTraco } from '../../../shared/utils/formatters.js';
import { listarBeneficiarios } from '../../beneficiarios/beneficiarios.service.js';
import { listarProdutos } from '../../produtos/produtos.service.js';
import {
  buscarEntregaCesta,
  excluirEntregaCesta,
  listarEntregasCesta,
  TAMANHO_PAGINA
} from './entregas-cesta.service.js';
import { abrirFormularioEntregaCesta } from './entregas-cesta.form.js';
import { abrirComprovanteEntregaCesta } from './entregas-cesta.comprovante.js';

/** Página de Entregas / Notas diárias. */
export function renderizarEntregasCesta() {
  const estado = { busca: '', page: 0, size: TAMANHO_PAGINA, ultimoTamanho: 0 };
  let sequencia = 0;
  let controlador = null;
  let aberturaFormulario = null;
  let formularioAberto = false;

  const busca = criarSearchField({
    rotulo: 'Pesquisar entregas',
    placeholder: 'Buscar por entidade ou responsável',
    aoBuscar: (texto) => {
      estado.busca = texto;
      estado.page = 0;
      carregar();
    }
  });
  const paginacao = criarPagination({
    pagina: 0,
    totalPaginas: 0,
    totalElementos: 0,
    tamanho: estado.size,
    tamanhos: [10, 20, 50, 100],
    aoMudar: (numero) => {
      estado.page = numero;
      carregar();
    },
    aoMudarTamanho: (tamanho) => {
      estado.size = tamanho;
      estado.page = 0;
      carregar();
    }
  });
  const paginacaoWrap = el('div', { class: 'entregas-cesta__paginacao' }, [paginacao.elemento]);
  const areaLista = el('div', { class: 'entregas-cesta__lista' }, [paginacaoWrap]);
  const tabela = criarDataTable({
    colunas: [
      { chave: 'dataEntrega', rotulo: 'Data da entrega', formatar: (linha) => formatarData(linha.dataEntrega) },
      { chave: 'beneficiario', rotulo: 'Entidade', formatar: (linha) => textoOuTraco(linha.beneficiario?.nome) },
      { chave: 'responsavel', rotulo: 'Responsável da entidade', formatar: (linha) => textoOuTraco(linha.beneficiario?.responsavel) },
      {
        chave: 'quantidadeCestas',
        rotulo: 'Cestas',
        alinhamento: 'fim',
        formatar: (linha) => Number.isFinite(Number(linha.quantidadeCestas)) ? String(linha.quantidadeCestas) : '—'
      },
      {
        chave: 'itens',
        rotulo: 'Itens',
        alinhamento: 'fim',
        formatar: (linha) => String(linha.quantidadeItens ?? 0)
      },
      {
        chave: 'totalKg',
        rotulo: 'Total (kg)',
        alinhamento: 'fim',
        formatar: (linha) => formatarQuantidade(linha.totalKg, { unidade: 'kg' })
      },
      {
        chave: 'registradoPor',
        rotulo: 'Registrado por',
        formatar: (linha) => textoOuTraco(linha.registradoPor?.nome)
      }
    ],
    linhas: [],
    carregando: true,
    vazio: 'Nenhuma entrega registrada.',
    larguraMinima: 1120,
    rotuloAcoes: 'Ações',
    rotuloCarregando: 'Carregando entregas...',
    acoes: (linha) => [
      criarActionMenu({
        acoes: [
          {
            rotulo: 'Visualizar comprovante',
            icone: 'visualizar',
            aoAcionar: () => visualizarComprovante(linha)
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

  const botaoNova = el('button', {
    type: 'button',
    class: 'btn btn--primary',
    onClick: abrirNova
  }, [
    el('span', { class: 'icone', html: icone('add'), 'aria-hidden': 'true' }),
    el('span', { text: 'Registrar entrega' })
  ]);
  const raiz = el('div', { class: 'entregas-cesta' }, [
    criarPageHeader({
      titulo: 'Notas diárias',
      descricao: 'Distribuição de cestas aos beneficiários.',
      acoes: [botaoNova]
    }),
    el('section', { class: 'card entregas-cesta__controles' }, [
      el('div', { class: 'entregas-cesta__busca' }, [busca.elemento])
    ]),
    el('section', { class: 'card' }, [
      areaLista
    ])
  ]);

  carregar();

  function montarLista() {
    substituirConteudo(areaLista, [tabela.elemento, paginacaoWrap]);
  }

  async function carregar() {
    if (controlador) controlador.abort();
    controlador = new AbortController();
    const atual = ++sequencia;
    tabela.atualizar({ carregando: true });
    montarLista();
    try {
      const resultado = await listarEntregasCesta({
        q: estado.busca,
        page: estado.page,
        size: estado.size,
        signal: controlador.signal
      });
      if (atual !== sequencia) return;
      if (!resultado || !Array.isArray(resultado.content)) {
        throw new Error('A resposta paginada das entregas é inválida.');
      }
      if (resultado.totalPages > 0 && estado.page >= resultado.totalPages) {
        estado.page = resultado.totalPages - 1;
        carregar();
        return;
      }
      const linhas = resultado.content;
      estado.page = resultado.totalPages === 0 ? 0 : resultado.page;
      estado.size = resultado.size;
      estado.ultimoTamanho = linhas.length;
      tabela.atualizar({
        linhas,
        carregando: false,
        vazio: estado.busca
          ? 'Nenhuma entrega corresponde à pesquisa.'
          : 'Nenhuma entrega registrada.',
        detalheVazio: estado.busca ? 'Tente outro termo ou limpe a pesquisa.' : null
      });
      paginacao.atualizar({
        pagina: resultado.page,
        totalPaginas: resultado.totalPages,
        totalElementos: resultado.totalElements,
        tamanho: resultado.size
      });
      montarLista();
    } catch (erro) {
      if (erro && erro.name === 'AbortError') return;
      if (atual !== sequencia) return;
      substituirConteudo(areaLista, criarListState({
        estado: 'erro',
        mensagem: 'Não foi possível carregar as entregas.',
        detalhe: erro && erro.message ? erro.message : null,
        aoTentarNovamente: carregar
      }));
    }
  }

  async function abrirNova() {
    if (aberturaFormulario || formularioAberto) return;
    botaoNova.disabled = true;
    aberturaFormulario = (async () => {
      try {
        const [listaBeneficiarios, listaProdutos] = await Promise.all([
          listarBeneficiarios().then(validarArray('beneficiários')),
          listarProdutos().then(validarArray('produtos'))
        ]);
        if (listaBeneficiarios.length === 0) {
          mostrarToast('Cadastre um beneficiário ativo antes de registrar uma entrega.', { tipo: 'erro' });
          return;
        }
        if (listaProdutos.length === 0) {
          mostrarToast('Cadastre um produto ativo antes de registrar uma entrega.', { tipo: 'erro' });
          return;
        }
        formularioAberto = true;
        abrirFormularioEntregaCesta({
          beneficiarios: listaBeneficiarios,
          produtos: listaProdutos,
          aoFechar: () => {
            formularioAberto = false;
            botaoNova.disabled = false;
          },
          aoSalvo: async (criada) => {
            mostrarToast('Entrega registrada.');
            await carregar();
            if (!criada || criada.id === null || criada.id === undefined) {
              mostrarToast('A entrega foi registrada, mas a resposta não trouxe o identificador para abrir o comprovante.', { tipo: 'erro' });
              return;
            }
            try {
              const detalhada = await buscarEntregaCesta(criada.id);
              abrirComprovanteEntregaCesta(detalhada);
            } catch (erro) {
              mostrarToast(
                erro && erro.message
                  ? 'Entrega registrada, mas não foi possível carregar o comprovante: ' + erro.message
                  : 'Entrega registrada, mas não foi possível carregar o comprovante.',
                { tipo: 'erro' }
              );
            }
          }
        });
      } catch (erro) {
        formularioAberto = false;
        mostrarToast(
          erro && erro.message ? erro.message : 'Não foi possível carregar os dados do formulário.',
          { tipo: 'erro' }
        );
      }
    })();

    try {
      await aberturaFormulario;
    } finally {
      aberturaFormulario = null;
      if (!formularioAberto) botaoNova.disabled = false;
    }
  }

  async function visualizarComprovante(linha) {
    try {
      const entrega = await buscarEntregaCesta(linha.id);
      abrirComprovanteEntregaCesta(entrega);
    } catch (erro) {
      mostrarToast(
        erro && erro.message ? erro.message : 'Não foi possível carregar o comprovante.',
        { tipo: 'erro' }
      );
    }
  }

  async function remover(linha) {
    const nome = textoOuTraco(linha.beneficiario?.nome, { vazio: 'beneficiário' });
    const confirmado = await confirmarAcao({
      titulo: 'Excluir entrega',
      mensagem: `Excluir a entrega registrada para "${nome}" em ${formatarData(linha.dataEntrega)}?`,
      detalhe: 'O registro da entrega e seus itens serão removidos permanentemente.',
      rotuloConfirmar: 'Excluir entrega',
      aoConfirmar: () => excluirEntregaCesta(linha.id)
    });
    if (!confirmado) return;
    mostrarToast('Entrega excluída.');
    if (estado.ultimoTamanho <= 1 && estado.page > 0) estado.page -= 1;
    await carregar();
  }

  return raiz;
}

function validarArray(nome) {
  return (resposta) => {
    if (!Array.isArray(resposta)) {
      throw new Error(`A resposta de ${nome} é inválida.`);
    }
    return resposta;
  };
}
