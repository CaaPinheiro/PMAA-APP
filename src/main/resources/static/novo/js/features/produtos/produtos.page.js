import { el, substituirConteudo } from '../../shared/utils/dom.js';
import { criarPageHeader } from '../../layout/page-header.js';
import { criarActionMenu } from '../../shared/components/action-menu.js';
import { confirmarAcao } from '../../shared/components/confirm-dialog.js';
import { criarDataTable } from '../../shared/components/data-table.js';
import { criarListState } from '../../shared/components/list-state.js';
import { criarSearchField } from '../../shared/components/search-field.js';
import { mostrarToast } from '../../shared/components/toast.js';
import { icone } from '../../layout/icons.js';
import { formatarBRL } from '../../shared/utils/money.js';
import { listarProdutos, desativarProduto } from './produtos.service.js';
import { abrirFormularioProduto } from './produtos.form.js';

/** Página de Produtos (/produtos). */
export function renderizarProdutos() {
  const estado = { busca: '', produtos: [], carregados: false };
  let sequenciaCarregamento = 0;
  let controlador = null;

  const busca = criarSearchField({
    rotulo: 'Pesquisar produtos',
    placeholder: 'Buscar por nome',
    aoBuscar: (texto) => {
      estado.busca = texto;
      carregar();
    }
  });

  const cabecalho = criarPageHeader({
    titulo: 'Produtos',
    descricao: 'Catálogo de produtos e preço por quilograma.',
    acoes: [
      el('button', {
        type: 'button',
        class: 'btn btn--primary',
        onClick: abrirNovo
      }, [
        el('span', { class: 'icone', html: icone('add'), 'aria-hidden': 'true' }),
        el('span', { text: 'Novo produto' })
      ])
    ]
  });

  const tabela = criarDataTable({
    colunas: [
      { chave: 'nome', rotulo: 'Produto' },
      {
        chave: 'precoKg',
        rotulo: 'Preço por kg',
        alinhamento: 'fim',
        formatar: (produto) => formatarBRL(produto.precoKg)
      }
    ],
    linhas: [],
    carregando: true,
    vazio: 'Nenhum produto ativo cadastrado.',
    rotuloAcoes: 'Ações',
    rotuloCarregando: 'Carregando produtos...',
    acoes: (produto) => [
      criarActionMenu({
        acoes: [
          { rotulo: 'Editar', icone: 'editar', aoAcionar: () => abrirEdicao(produto) },
          {
            rotulo: 'Desativar',
            perigo: true,
            aoAcionar: () => desativar(produto)
          }
        ]
      }).elemento
    ]
  });

  const areaLista = el('section', { class: 'card' }, tabela.elemento);
  const raiz = el('div', { class: 'produtos' }, [
    cabecalho,
    el('section', { class: 'card produtos__controles' }, [busca.elemento]),
    areaLista
  ]);

  carregar();
  return raiz;

  async function carregar() {
    if (controlador) controlador.abort();
    controlador = new AbortController();
    const atual = ++sequenciaCarregamento;
    estado.carregados = false;
    tabela.atualizar({ carregando: true });
    substituirConteudo(areaLista, tabela.elemento);

    try {
      const resposta = await listarProdutos(estado.busca, { signal: controlador.signal });
      if (atual !== sequenciaCarregamento) return;
      if (!Array.isArray(resposta)) {
        throw new Error('A resposta da lista de produtos é inválida.');
      }
      estado.produtos = resposta;
      estado.carregados = true;
      atualizarTabela();
    } catch (erro) {
      if (erro && erro.name === 'AbortError') return;
      if (atual !== sequenciaCarregamento) return;
      substituirConteudo(
        areaLista,
        criarListState({
          estado: 'erro',
          mensagem: 'Não foi possível carregar os produtos.',
          detalhe: erro && erro.message ? erro.message : null,
          aoTentarNovamente: carregar
        })
      );
    }
  }

  function atualizarTabela() {
    if (!estado.carregados) return;

    const produtos = estado.produtos;

    tabela.atualizar({
      linhas: produtos,
      carregando: false,
      vazio: estado.busca
        ? 'Nenhum produto corresponde à pesquisa.'
        : 'Nenhum produto ativo cadastrado.',
      detalheVazio: estado.busca ? 'Tente outro nome ou limpe a pesquisa.' : null
    });
    substituirConteudo(areaLista, tabela.elemento);
  }

  function abrirNovo() {
    abrirFormularioProduto({
      aoSalvo: async () => {
        mostrarToast('Produto cadastrado.');
        await carregar();
      }
    });
  }

  function abrirEdicao(produto) {
    abrirFormularioProduto({
      produto,
      aoSalvo: async () => {
        mostrarToast('Produto atualizado.');
        await carregar();
      }
    });
  }

  async function desativar(produto) {
    const confirmado = await confirmarAcao({
      titulo: 'Desativar produto',
      mensagem: `Desativar "${produto.nome}"?`,
      detalhe:
        'O produto deixará de aparecer nas opções para novos registros. O cadastro será preservado no banco de dados, assim como os vínculos existentes com agricultores e os registros históricos.',
      rotuloConfirmar: 'Desativar',
      aoConfirmar: () => desativarProduto(produto.id)
    });

    if (!confirmado) return;
    mostrarToast('Produto desativado.');
    await carregar();
  }
}
