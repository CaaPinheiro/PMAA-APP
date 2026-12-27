import { el } from '../../shared/utils/dom.js';
import { abrirModal } from '../../shared/components/modal.js';
import { criarFormSection } from '../../shared/components/form-section.js';
import { ROLE_LABELS, ROLES } from '../../core/permissions.js';
import { obrigatorio, validarCampos } from '../../shared/utils/validators.js';
import { atualizarFuncionario, criarFuncionario } from './funcionarios.service.js';

const TAMANHO_MINIMO_SENHA = 6;

/**
 * Abre o formulário de cadastro ou edição de funcionário.
 *
 * @param {{
 *   funcionario?: object|null,
 *   proprioUsuario?: boolean,
 *   aoSalvo?: (() => void)|null
 * }} opcoes
 */
export function abrirFormularioFuncionario({
  funcionario = null,
  proprioUsuario = false,
  aoSalvo = null
} = {}) {
  const edicao = Boolean(funcionario);
  const nome = criarInput({
    id: 'funcionario-nome',
    rotulo: 'Nome completo',
    valor: funcionario?.nome,
    required: true,
    maxlength: 150,
    autocomplete: 'name'
  });
  const cargo = criarInput({
    id: 'funcionario-cargo',
    rotulo: 'Cargo',
    valor: funcionario?.cargo,
    required: true,
    maxlength: 80
  });
  const login = criarInput({
    id: 'funcionario-login',
    rotulo: 'Login',
    valor: funcionario?.login,
    required: true,
    maxlength: 40,
    autocomplete: 'username',
    readonly: edicao
  });
  const senha = edicao
    ? null
    : criarInput({
        id: 'funcionario-senha',
        rotulo: 'Senha',
        type: 'password',
        required: true,
        autocomplete: 'new-password',
        dica: `Mínimo de ${TAMANHO_MINIMO_SENHA} caracteres.`
      });
  const papel = el('select', {
    id: 'funcionario-papel',
    class: 'field__control',
    required: true,
    disabled: proprioUsuario
  });
  [ROLES.FUNCIONARIO, ROLES.ADMINISTRADOR].forEach((valor) => {
    papel.appendChild(el('option', { value: valor, text: ROLE_LABELS[valor] }));
  });
  papel.value = funcionario?.papel || ROLES.FUNCIONARIO;

  const conteudo = el('div', { class: 'funcionario-form' }, [
    criarFormSection({
      titulo: edicao ? 'Dados do funcionário' : 'Dados de acesso',
      icone: 'agricultores',
      descricao: edicao
        ? 'O login não pode ser alterado nesta operação.'
        : 'Funcionários novos recebem o perfil Funcionário por padrão.',
      conteudo: [
        campo(nome),
        campo(cargo),
        campo(login, edicao ? 'O login não pode ser alterado.' : null),
        senha ? campo(senha, senha.dica) : null,
        campo({ input: papel, rotulo: 'Perfil' }, proprioUsuario
          ? 'Você não pode alterar o próprio perfil.'
          : 'Administradores têm acesso às operações administrativas.')
      ]
    })
  ]);

  abrirModal({
    titulo: edicao ? 'Editar funcionário' : 'Cadastrar funcionário',
    conteudo,
    acoes: [
      {
        rotulo: 'Cancelar',
        variante: 'secundaria',
        aoAcionar: (contexto) => contexto.fechar()
      },
      {
        rotulo: edicao ? 'Salvar alterações' : 'Cadastrar',
        variante: 'primaria',
        fecharAoAcionar: false,
        aoAcionar: (contexto) => salvar(contexto)
      }
    ]
  });

  async function salvar(contexto) {
    contexto.limparErro();

    const dados = {
      nome: nome.input.value.trim(),
      cargo: cargo.input.value.trim(),
      papel: proprioUsuario ? funcionario.papel : papel.value
    };
    if (edicao) {
      dados.login = funcionario.login;
    } else {
      dados.login = login.input.value.trim();
      dados.senha = senha.input.value;
    }

    const regras = {
      nome: { valor: dados.nome, regras: [obrigatorio], mensagem: 'Informe o nome do funcionário.' },
      cargo: { valor: dados.cargo, regras: [obrigatorio], mensagem: 'Informe o cargo do funcionário.' }
    };
    if (!edicao) {
      regras.login = { valor: dados.login, regras: [obrigatorio], mensagem: 'Informe o login.' };
      regras.senha = {
        valor: dados.senha,
        regras: [
          obrigatorio,
          (valor) => String(valor).length >= TAMANHO_MINIMO_SENHA
        ],
        mensagem: `Informe uma senha com no mínimo ${TAMANHO_MINIMO_SENHA} caracteres.`
      };
    }

    const mensagem = Object.values(validarCampos(regras))[0];
    if (mensagem) {
      contexto.mostrarErro(mensagem);
      return false;
    }

    if (![ROLES.FUNCIONARIO, ROLES.ADMINISTRADOR].includes(dados.papel)) {
      contexto.mostrarErro('Selecione um perfil válido.');
      return false;
    }

    const payload = edicao
      ? { nome: dados.nome, cargo: dados.cargo, papel: dados.papel }
      : {
          nome: dados.nome,
          cargo: dados.cargo,
          login: dados.login,
          senha: dados.senha,
          papel: dados.papel
        };

    contexto.definirProcessando(true);
    try {
      if (edicao) await atualizarFuncionario(funcionario.id, payload);
      else await criarFuncionario(payload);
      contexto.fechar();
      if (aoSalvo) await aoSalvo();
    } catch (erro) {
      contexto.definirProcessando(false);
      contexto.mostrarErro(erro && erro.message
        ? erro.message
        : 'Não foi possível salvar o funcionário.');
    }
    return false;
  }
}

function campo({ input, rotulo }, dica = null) {
  return el('div', { class: 'field' }, [
    el('label', { class: 'field__label', for: input.id, text: rotulo + (input.required ? ' *' : '') }),
    input,
    dica ? el('p', { class: 'field__hint', text: dica }) : null
  ]);
}

function criarInput({
  id,
  rotulo,
  valor = '',
  type = 'text',
  required = false,
  maxlength = null,
  autocomplete = null,
  readonly = false,
  dica = null
}) {
  const input = el('input', {
    id,
    type,
    class: 'field__control',
    required,
    maxlength,
    autocomplete,
    readonly,
    value: valor || ''
  });
  return { input, rotulo, dica };
}
