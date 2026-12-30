import { el, substituirConteudo } from '../../shared/utils/dom.js';
import { criarPageHeader } from '../../layout/page-header.js';
import { criarActionMenu } from '../../shared/components/action-menu.js';
import { confirmarAcao } from '../../shared/components/confirm-dialog.js';
import { criarDataTable } from '../../shared/components/data-table.js';
import { criarListState } from '../../shared/components/list-state.js';
import { criarSearchField } from '../../shared/components/search-field.js';
import { mostrarToast } from '../../shared/components/toast.js';
import { icone } from '../../layout/icons.js';
import { formatarTelefone, textoOuTraco } from '../../shared/utils/formatters.js';
import { normalizarTexto } from '../../shared/utils/texto.js';
import { FAIXAS_ETARIAS, TIPOS_REFEICAO } from './beneficiarios.constants.js';
import { desativarBeneficiario, listarBeneficiarios } from './beneficiarios.service.js';
import { abrirFormularioBeneficiario } from './beneficiarios.form.js';

const ROTULOS_FAIXAS = new Map(FAIXAS_ETARIAS.map(({ valor, rotulo }) => [valor, rotulo]));
const ROTULOS_REFEICOES = new Map(TIPOS_REFEICAO.map(({ valor, rotulo }) => [valor, rotulo]));

/** Página de Beneficiários (/beneficiarios). */
export function renderizarBeneficiarios() {
  const estado = { busca: '', beneficiarios: [], carregados: false };
  let sequenciaCarregamento = 0;

  const busca = criarSearchField({
    rotulo: 'Pesquisar beneficiários',
    placeholder: 'Buscar por nome ou responsável',
    aoBuscar: (texto) => {
      estado.busca = texto;
      atualizarTabela();
    }
  });

  const cabecalho = criarPageHeader({
    titulo: 'Beneficiários',
    descricao: 'Entidades que recebem as cestas do programa.',
    acoes: [
      el('button', {
        type: 'button',
        class: 'btn btn--primary',
        onClick: abrirNovo
      }, [
        el('span', { class: 'icone', html: icone('add'), 'aria-hidden': 'true' }),
        el('span', { text: 'Novo beneficiário' })
      ])
    ]
  });

  const tabela = criarDataTable({
    colunas: [
      { chave: 'nome', rotulo: 'Entidade' },
      { chave: 'responsavel', rotulo: 'Responsável' },
      {
        chave: 'telefone',
        rotulo: 'Telefone',
        formatar: (beneficiario) => formatarTelefone(beneficiario.telefone)
      },
      {
        chave: 'bairroComunidade',
        rotulo: 'Bairro/Comunidade',
        formatar: (beneficiario) => textoOuTraco(beneficiario.endereco?.bairroComunidade)
      },
      {
        chave: 'publicoAtendido',
        rotulo: 'Público atendido',
        formatar: (beneficiario) => formatarEnum(beneficiario.publicoAtendido, ROTULOS_FAIXAS)
      },
      {
        chave: 'refeicoesOfertadas',
        rotulo: 'Refeições ofertadas',
        formatar: (beneficiario) => formatarEnum(beneficiario.refeicoesOfertadas, ROTULOS_REFEICOES)
      }
    ],
    linhas: [],
    carregando: true,
    vazio: 'Nenhum beneficiário ativo cadastrado.',
    larguraMinima: 1080,
    rotuloAcoes: 'Ações',
    rotuloCarregando: 'Carregando beneficiários...',
    acoes: (beneficiario) => [
      criarActionMenu({
        acoes: [
          { rotulo: 'Editar', icone: 'editar', aoAcionar: () => abrirEdicao(beneficiario) },
          {
            rotulo: 'Desativar',
            perigo: true,
            aoAcionar: () => desativar(beneficiario)
          }
        ]
      }).elemento
    ]
  });

  const areaLista = el('section', { class: 'card' }, tabela.elemento);
  const raiz = el('div', { class: 'beneficiarios' }, [
    cabecalho,
    el('section', { class: 'card' }, [busca.elemento]),
    areaLista
  ]);

  carregar();
  return raiz;

  async function carregar() {
    const atual = ++sequenciaCarregamento;
    estado.carregados = false;
    tabela.atualizar({ carregando: true });
    substituirConteudo(areaLista, tabela.elemento);

    try {
      const resposta = await listarBeneficiarios();
      if (atual !== sequenciaCarregamento) return;
      if (!Array.isArray(resposta)) {
        throw new Error('A resposta da lista de beneficiários é inválida.');
      }

      estado.beneficiarios = resposta;
      estado.carregados = true;
      atualizarTabela();
    } catch (erro) {
      if (atual !== sequenciaCarregamento) return;
      substituirConteudo(
        areaLista,
        criarListState({
          estado: 'erro',
          mensagem: 'Não foi possível carregar os beneficiários.',
          detalhe: erro && erro.message ? erro.message : null,
          aoTentarNovamente: carregar
        })
      );
    }
  }

  function atualizarTabela() {
    if (!estado.carregados) return;

    const termos = normalizarTexto(estado.busca).split(/\s+/).filter(Boolean);
    const beneficiarios = estado.beneficiarios.filter((beneficiario) => {
      const campos = [
        beneficiario.nome,
        beneficiario.responsavel
      ].map(normalizarTexto);

      return termos.every((termo) =>
        campos.some((valor) =>
          valor.split(/[^\p{L}\p{N}]+/u).some((palavra) => palavra.startsWith(termo))
        )
      );
    });

    tabela.atualizar({
      linhas: beneficiarios,
      carregando: false,
      vazio: estado.busca
        ? 'Nenhum beneficiário corresponde à pesquisa.'
        : 'Nenhum beneficiário ativo cadastrado.',
      detalheVazio: estado.busca ? 'Tente outro termo ou limpe a pesquisa.' : null
    });
    substituirConteudo(areaLista, tabela.elemento);
  }

  function abrirNovo() {
    abrirFormularioBeneficiario({
      aoSalvo: async () => {
        mostrarToast('Beneficiário cadastrado.');
        await carregar();
      }
    }).catch((erro) => {
      mostrarToast(
        erro && erro.message ? erro.message : 'Não foi possível abrir o formulário.',
        { tipo: 'erro' }
      );
    });
  }

  async function abrirEdicao(beneficiario) {
    try {
      await abrirFormularioBeneficiario({
        beneficiario,
        aoSalvo: async () => {
          mostrarToast('Beneficiário atualizado.');
          await carregar();
        }
      });
    } catch (erro) {
      mostrarToast(
        erro && erro.message ? erro.message : 'Não foi possível carregar os dados do beneficiário.',
        { tipo: 'erro' }
      );
    }
  }

  async function desativar(beneficiario) {
    const confirmado = await confirmarAcao({
      titulo: 'Desativar beneficiário',
      mensagem: `Desativar "${beneficiario.nome}"?`,
      detalhe:
        'O beneficiário deixará de aparecer nas listagens usuais. O cadastro não será excluído fisicamente, e as entregas e referências históricas serão preservadas. A interface atual não oferece reativação.',
      rotuloConfirmar: 'Desativar',
      aoConfirmar: () => desativarBeneficiario(beneficiario.id)
    });

    if (!confirmado) return;
    mostrarToast('Beneficiário desativado.');
    await carregar();
  }
}

function formatarEnum(valores, rotulos) {
  if (!Array.isArray(valores) || valores.length === 0) return '—';
  return valores.map((valor) => rotulos.get(valor) || String(valor)).join(', ');
}
