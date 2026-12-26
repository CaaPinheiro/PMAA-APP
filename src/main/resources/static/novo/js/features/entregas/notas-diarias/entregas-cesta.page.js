import { el, substituirConteudo } from '../../../shared/utils/dom.js';
import { criarPageHeader } from '../../../layout/page-header.js';
import { criarDataTable } from '../../../shared/components/data-table.js';
import { criarSearchField } from '../../../shared/components/search-field.js';
import { criarListState } from '../../../shared/components/list-state.js';
import { criarActionMenu } from '../../../shared/components/action-menu.js';
import { confirmarAcao } from '../../../shared/components/confirm-dialog.js';
import { mostrarToast } from '../../../shared/components/toast.js';
import { formatarData } from '../../../shared/utils/dates.js';
import { formatarQuantidade, textoOuTraco } from '../../../shared/utils/formatters.js';
import { listarBeneficiarios } from '../../beneficiarios/beneficiarios.service.js';
import { listarProdutos } from '../../produtos/produtos.service.js';
import {
  buscarEntregaCesta,
  excluirEntregaCesta,
  listarEntregasCesta
} from './entregas-cesta.service.js';
import { abrirFormularioEntregaCesta } from './entregas-cesta.form.js';
import { abrirComprovanteEntregaCesta } from './entregas-cesta.comprovante.js';

/** Página de Entregas / Notas diárias. */
export function renderizarEntregasCesta() {
  const estado = { busca: '', entregas: [] };
  let sequencia = 0;
  let controlador = null;
  let carregando = true;
  let erroCarregamento = false;
  let aberturaFormulario = null;
  let formularioAberto = false;

  const busca = criarSearchField({
    rotulo: 'Pesquisar entregas',
    placeholder: 'Buscar por entidade ou responsável',
    aoBuscar: (texto) => {
      estado.busca = texto;
      atualizarTabela();
    }
  });
  const areaLista = el('div', { class: 'entregas-cesta__lista' });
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
        formatar: (linha) => String(Array.isArray(linha.itens) ? linha.itens.length : 0)
      },
      {
        chave: 'totalKg',
        rotulo: 'Total (kg)',
        alinhamento: 'fim',
        formatar: (linha) => formatarQuantidade(somarKg(linha.itens), { unidade: 'kg' })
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
    text: 'Registrar entrega',
    onClick: abrirNova
  });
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

  async function carregar() {
    if (controlador) controlador.abort();
    controlador = new AbortController();
    const atual = ++sequencia;
    carregando = true;
    erroCarregamento = false;
    tabela.atualizar({ carregando: true });
    substituirConteudo(areaLista, tabela.elemento);
    try {
      const resultado = await listarEntregasCesta('', { signal: controlador.signal });
      if (atual !== sequencia) return;
      if (!Array.isArray(resultado)) {
        throw new Error('A resposta da lista de entregas é inválida.');
      }
      estado.entregas = resultado;
      carregando = false;
      atualizarTabela();
    } catch (erro) {
      if (erro && erro.name === 'AbortError') return;
      if (atual !== sequencia) return;
      carregando = false;
      erroCarregamento = true;
      substituirConteudo(areaLista, criarListState({
        estado: 'erro',
        mensagem: 'Não foi possível carregar as entregas.',
        detalhe: erro && erro.message ? erro.message : null,
        aoTentarNovamente: carregar
      }));
    }
  }

  function atualizarTabela() {
    if (carregando || erroCarregamento) return;

    const termo = normalizarBusca(estado.busca);
    const entregas = estado.entregas.filter((entrega) => {
      const campos = [
        entrega.beneficiario && entrega.beneficiario.nome,
        entrega.beneficiario && entrega.beneficiario.responsavel
      ];
      return campos.some((valor) =>
        normalizarBusca(valor).includes(termo)
      );
    });

    tabela.atualizar({
      linhas: entregas,
      carregando: false,
      vazio: estado.busca
        ? 'Nenhuma entrega corresponde à pesquisa.'
        : 'Nenhuma entrega registrada.',
      detalheVazio: estado.busca ? 'Tente outro termo ou limpe a pesquisa.' : null
    });
    substituirConteudo(areaLista, tabela.elemento);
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

function somarKg(itens) {
  if (!Array.isArray(itens)) return 0;
  return itens.reduce((total, item) => {
    const quantidade = Number(item.quantidadeKg);
    return Number.isFinite(quantidade) ? total + quantidade : total;
  }, 0);
}

function normalizarBusca(valor) {
  return String(valor || '')
    .normalize('NFD')
    .replace(/\p{Diacritic}/gu, '')
    .toLocaleLowerCase('pt-BR');
}
