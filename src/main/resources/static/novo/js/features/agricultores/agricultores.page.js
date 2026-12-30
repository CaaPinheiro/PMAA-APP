import { el, substituirConteudo } from '../../shared/utils/dom.js';
import { criarPageHeader } from '../../layout/page-header.js';
import { criarSearchField } from '../../shared/components/search-field.js';
import { criarDataTable } from '../../shared/components/data-table.js';
import { criarPagination } from '../../shared/components/pagination.js';
import { criarListState } from '../../shared/components/list-state.js';
import { criarActionMenu } from '../../shared/components/action-menu.js';
import { confirmarAcao } from '../../shared/components/confirm-dialog.js';
import { mostrarToast } from '../../shared/components/toast.js';
import { icone } from '../../layout/icons.js';
import { formatarDocumento, formatarTelefone, textoOuTraco } from '../../shared/utils/formatters.js';
import { formatarData } from '../../shared/utils/dates.js';
import {
  TAMANHO_PAGINA,
  listarAgricultores,
  listarProdutosAtivos,
  buscarAgricultor,
  excluirAgricultor
} from './agricultores.service.js';
import { abrirFormularioAgricultor } from './agricultores.form.js';

/**
 * Página de Agricultores (/agricultores).
 * A listagem é paginada pelo backend.
 */
export function renderizarAgricultores() {
  const estado = {
    q: '',
    page: 0,
    size: TAMANHO_PAGINA,
    sort: 'nome',
    direction: 'asc',
    ultimoTamanho: 0
  };

  let sequencia = 0;
  let controlador = null;
  let produtosCache = null;

  const busca = criarSearchField({
    rotulo: 'Pesquisar agricultores',
    placeholder: 'Buscar por nome, CPF ou DAP',
    aoBuscar: (texto) => {
      estado.q = texto;
      estado.page = 0;
      carregar();
    }
  });

  const botaoNovo = el('button', {
    type: 'button',
    class: 'btn btn--primary',
    onClick: abrirNovo
  }, [
    el('span', { class: 'icone', html: icone('add'), 'aria-hidden': 'true' }),
    el('span', { text: 'Novo agricultor' })
  ]);

  const cabecalho = criarPageHeader({
    titulo: 'Agricultores',
    descricao: 'Produtores familiares fornecedores do programa.',
    acoes: [botaoNovo]
  });

  const colunas = [
    { chave: 'nome', rotulo: 'Nome', ordenavel: true },
    { chave: 'cpf', rotulo: 'CPF', formatar: (linha) => formatarDocumento(linha.cpf) },
    { chave: 'telefone', rotulo: 'Telefone', formatar: (linha) => formatarTelefone(linha.telefone) },
    { chave: 'numeroDap', rotulo: 'Nº DAP' },
    { chave: 'validadeDap', rotulo: 'Validade DAP', formatar: (linha) => formatarData(linha.validadeDap) },
    { chave: 'cidade', rotulo: 'Município', formatar: (linha) => textoOuTraco(linha.endereco?.cidade) },
    { chave: 'uf', rotulo: 'UF', formatar: (linha) => textoOuTraco(linha.endereco?.uf) },
    {
      chave: 'produtos',
      rotulo: 'Produtos',
      formatar: (linha) => {
        const total = (linha.produtosFornecidos || []).length;
        return total ? `${total} produto(s)` : '—';
      }
    }
  ];

  const tabela = criarDataTable({
    colunas,
    linhas: [],
    carregando: true,
    vazio: 'Nenhum agricultor encontrado.',
    larguraMinima: 900,
    ordenacao: { campo: estado.sort, direcao: estado.direction },
    aoOrdenar,
    rotuloAcoes: 'Ações',
    rotuloCarregando: 'Carregando agricultores...',
    acoes: (linha) => [
      criarActionMenu({
        acoes: [
          { rotulo: 'Editar', icone: 'editar', aoAcionar: () => abrirEdicao(linha) },
          { rotulo: 'Excluir', icone: 'excluir', perigo: true, aoAcionar: () => remover(linha) }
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

  const paginacaoWrap = el('div', { class: 'agricultores__paginacao' }, [paginacao.elemento]);
  const areaLista = el('div', { class: 'agricultores__lista' }, [tabela.elemento, paginacaoWrap]);

  const raiz = el('div', { class: 'agricultores' }, [
    cabecalho,
    el('section', { class: 'card agricultores__controles' }, [
      el('div', { class: 'agricultores__busca' }, [busca.elemento])
    ]),
    el('section', { class: 'card' }, [areaLista])
  ]);

  function montarLista() {
    substituirConteudo(areaLista, [tabela.elemento, paginacaoWrap]);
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
      const pagina = await listarAgricultores({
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
        vazio: 'Nenhum agricultor encontrado.',
        detalheVazio: temBusca() ? 'Ajuste a busca.' : null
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
          mensagem: 'Não foi possível carregar os agricultores.',
          detalhe: erro && erro.message ? erro.message : null,
          aoTentarNovamente: carregar
        })
      );
    }
  }

  function temBusca() {
    return Boolean(estado.q);
  }

  async function obterProdutos({ recarregar = false } = {}) {
    if (recarregar || !produtosCache) produtosCache = await listarProdutosAtivos();
    return produtosCache;
  }

  async function abrirNovo() {
    try {
      const produtos = await obterProdutos();
      abrirFormularioAgricultor({
        agricultor: null,
        produtos,
        aoSalvo: () => {
          mostrarToast('Agricultor cadastrado.');
          carregar();
        }
      });
    } catch (erro) {
      mostrarToast(erro && erro.message ? erro.message : 'Não foi possível carregar os produtos.', { tipo: 'erro' });
    }
  }

  async function abrirEdicao(linha) {
    try {
      // Atualiza catálogo e agricultor em paralelo: o catálogo evita oferecer
      // produtos desativados e a consulta individual traz o estado atual dos
      // vínculos (inclusive produtos desativados após a listagem).
      const [produtos, agricultor] = await Promise.all([
        obterProdutos({ recarregar: true }),
        buscarAgricultor(linha.id)
      ]);
      abrirFormularioAgricultor({
        agricultor,
        produtos,
        aoSalvo: () => {
          mostrarToast('Agricultor atualizado.');
          carregar();
        }
      });
    } catch (erro) {
      mostrarToast(
        erro && erro.message ? erro.message : 'Não foi possível carregar os dados do agricultor.',
        { tipo: 'erro' }
      );
    }
  }

  async function remover(linha) {
    const confirmado = await confirmarAcao({
      titulo: 'Excluir agricultor',
      mensagem: `Excluir o agricultor "${linha.nome}"?`,
      detalhe: 'O histórico de entregas e pagamentos é preservado.',
      aoConfirmar: () => excluirAgricultor(linha.id)
    });

    if (!confirmado) return;

    mostrarToast('Agricultor excluído.');
    if (estado.ultimoTamanho <= 1 && estado.page > 0) {
      estado.page -= 1;
    }
    carregar();
  }

  carregar();
  return raiz;
}
