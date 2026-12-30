import { el, substituirConteudo } from '../../shared/utils/dom.js';
import { criarPageHeader } from '../../layout/page-header.js';
import { criarActionMenu } from '../../shared/components/action-menu.js';
import { confirmarAcao } from '../../shared/components/confirm-dialog.js';
import { criarDataTable } from '../../shared/components/data-table.js';
import { criarListState } from '../../shared/components/list-state.js';
import { criarSearchField } from '../../shared/components/search-field.js';
import { mostrarToast } from '../../shared/components/toast.js';
import { icone } from '../../layout/icons.js';
import { textoOuTraco } from '../../shared/utils/formatters.js';
import { normalizarTexto } from '../../shared/utils/texto.js';
import { getCurrentUser } from '../../core/auth.js';
import { ROLE_LABELS } from '../../core/permissions.js';
import { abrirFormularioFuncionario } from './funcionarios.form.js';
import { abrirRedefinicaoSenhaFuncionario } from './funcionarios.senha.modal.js';
import {
  alternarAtivoFuncionario,
  listarFuncionarios
} from './funcionarios.service.js';

/** Página administrativa de Funcionários (/funcionarios). */
export function renderizarFuncionarios() {
  const estado = {
    busca: '',
    funcionarios: [],
    carregados: false,
    carregando: false,
    recarregarPendente: false
  };

  const busca = criarSearchField({
    rotulo: 'Pesquisar funcionários',
    placeholder: 'Buscar por nome, cargo ou login',
    aoBuscar: (texto) => {
      estado.busca = texto;
      atualizarTabela();
    }
  });

  const cabecalho = criarPageHeader({
    titulo: 'Funcionários',
    descricao: 'Funcionários com acesso ao Integra PMAA, incluindo contas inativas.',
    acoes: [
      el('button', {
        type: 'button',
        class: 'btn btn--primary',
        onClick: abrirNovo
      }, [
        el('span', { class: 'icone', html: icone('add'), 'aria-hidden': 'true' }),
        el('span', { text: 'Novo funcionário' })
      ])
    ]
  });

  const tabela = criarDataTable({
    colunas: [
      { chave: 'nome', rotulo: 'Nome' },
      { chave: 'cargo', rotulo: 'Cargo', formatar: (funcionario) => textoOuTraco(funcionario.cargo) },
      { chave: 'login', rotulo: 'Login' },
      {
        chave: 'papel',
        rotulo: 'Perfil',
        formatar: (funcionario) => ROLE_LABELS[funcionario.papel] || textoOuTraco(funcionario.papel)
      },
      {
        chave: 'ativo',
        rotulo: 'Situação',
        formatar: (funcionario) => el('span', {
          class: `badge ${funcionario.ativo ? 'badge--success' : 'badge--danger'}`,
          text: funcionario.ativo ? 'Ativo' : 'Inativo'
        })
      }
    ],
    linhas: [],
    carregando: true,
    vazio: 'Nenhum funcionário cadastrado.',
    larguraMinima: 720,
    rotuloCarregando: 'Carregando funcionários...',
    rotuloAcoes: 'Ações',
    acoes: (funcionario) => [
      criarActionMenu({
        acoes: [
          { rotulo: 'Editar', icone: 'editar', aoAcionar: () => abrirEdicao(funcionario) },
          { rotulo: 'Redefinir senha', icone: 'chave', aoAcionar: () => redefinirSenha(funcionario) },
          {
            rotulo: funcionario.ativo ? 'Desativar' : 'Ativar',
            icone: funcionario.ativo ? 'excluir' : null,
            perigo: funcionario.ativo,
            aoAcionar: () => alternarAtivo(funcionario)
          }
        ]
      }).elemento
    ]
  });

  const areaLista = el('section', { class: 'card' }, tabela.elemento);
  const raiz = el('div', { class: 'funcionarios' }, [
    cabecalho,
    el('section', { class: 'card' }, [busca.elemento]),
    areaLista
  ]);

  carregar();
  return raiz;

  async function carregar() {
    if (estado.carregando) {
      estado.recarregarPendente = true;
      return;
    }
    estado.carregando = true;
    estado.carregados = false;
    tabela.atualizar({ carregando: true });
    substituirConteudo(areaLista, tabela.elemento);

    try {
      const resposta = await listarFuncionarios();
      if (!Array.isArray(resposta)) {
        throw new Error('A resposta da lista de funcionários é inválida.');
      }

      estado.funcionarios = resposta;
      estado.carregados = true;
      atualizarTabela();
    } catch (erro) {
      substituirConteudo(
        areaLista,
        criarListState({
          estado: 'erro',
          mensagem: 'Não foi possível carregar os funcionários.',
          detalhe: erro && erro.message ? erro.message : null,
          aoTentarNovamente: carregar
        })
      );
    } finally {
      estado.carregando = false;
      if (estado.recarregarPendente) {
        estado.recarregarPendente = false;
        await carregar();
      }
    }
  }

  function atualizarTabela() {
    if (!estado.carregados) return;

    const termos = normalizarTexto(estado.busca).split(/\s+/).filter(Boolean);
    const funcionarios = estado.funcionarios.filter((funcionario) => {
      const campos = [funcionario.nome, funcionario.cargo, funcionario.login].map(normalizarTexto);
      return termos.every((termo) => campos.some((campo) => campo.includes(termo)));
    });

    tabela.atualizar({
      linhas: funcionarios,
      carregando: false,
      vazio: estado.busca
        ? 'Nenhum funcionário corresponde à pesquisa.'
        : 'Nenhum funcionário cadastrado.',
      detalheVazio: estado.busca ? 'Tente outro termo ou limpe a pesquisa.' : null
    });
    substituirConteudo(areaLista, tabela.elemento);
  }

  function proprioUsuario(funcionario) {
    const usuario = getCurrentUser();
    return Boolean(usuario && Number(usuario.id) === Number(funcionario.id));
  }

  function abrirNovo() {
    abrirFormularioFuncionario({
      aoSalvo: async () => {
        mostrarToast('Funcionário cadastrado.');
        await carregar();
      }
    });
  }

  function abrirEdicao(funcionario) {
    abrirFormularioFuncionario({
      funcionario,
      proprioUsuario: proprioUsuario(funcionario),
      aoSalvo: async () => {
        mostrarToast('Funcionário atualizado.');
        await carregar();
      }
    });
  }

  function redefinirSenha(funcionario) {
    abrirRedefinicaoSenhaFuncionario({
      funcionario,
      proprioUsuario: proprioUsuario(funcionario),
      aoSalvo: async () => {
        mostrarToast('Senha redefinida. Todas as sessões anteriores do funcionário foram invalidadas.');
        await carregar();
      }
    });
  }

  async function alternarAtivo(funcionario) {
    if (proprioUsuario(funcionario)) {
      mostrarToast('Não é permitido alterar a situação da própria conta pelo módulo administrativo.', {
        tipo: 'erro'
      });
      return;
    }

    const ativar = !funcionario.ativo;
    const confirmado = await confirmarAcao({
      titulo: ativar ? 'Ativar funcionário' : 'Desativar funcionário',
      mensagem: `${ativar ? 'Ativar' : 'Desativar'} "${funcionario.nome}"?`,
      detalhe: ativar
        ? 'A conta voltará a permitir novos acessos. Sessões e tokens anteriores não serão restaurados; será necessário entrar novamente.'
        : 'A conta perderá acesso imediatamente. Todas as sessões existentes do funcionário serão invalidadas. O registro e o histórico serão preservados. Não é possível desativar o último administrador ativo.',
      rotuloConfirmar: ativar ? 'Ativar' : 'Desativar',
      aoConfirmar: () => alternarAtivoFuncionario(funcionario.id)
    });

    if (!confirmado) return;
    mostrarToast(ativar ? 'Funcionário ativado.' : 'Funcionário desativado; as sessões existentes foram invalidadas.');
    await carregar();
  }
}
