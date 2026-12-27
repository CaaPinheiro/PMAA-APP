import { el } from '../../shared/utils/dom.js';
import { abrirModal } from '../../shared/components/modal.js';
import { criarFormSection } from '../../shared/components/form-section.js';
import { validarCampos } from '../../shared/utils/validators.js';
import { logoutLocal, registrarAviso } from '../../core/auth.js';
import { navegar } from '../../core/router.js';
import { redefinirSenhaFuncionario } from './funcionarios.service.js';

const TAMANHO_MINIMO_SENHA = 6;

/**
 * @param {{
 *   funcionario: { id: number|string, nome: string },
 *   proprioUsuario?: boolean,
 *   aoSalvo?: (() => void)|null
 * }} opcoes
 */
export function abrirRedefinicaoSenhaFuncionario({
  funcionario,
  proprioUsuario = false,
  aoSalvo = null
}) {
  const novaSenha = criarCampo('funcionario-senha-nova', 'Nova senha');
  const confirmacao = criarCampo('funcionario-senha-confirmacao', 'Confirmar nova senha');
  const formulario = el('form', { class: 'form-stack', novalidate: true }, [
    novaSenha.campo,
    confirmacao.campo
  ]);

  const modal = abrirModal({
    titulo: 'Redefinir senha',
    descricao: `Defina uma nova senha para ${funcionario.nome}.`,
    conteudo: el('div', { class: 'funcionario-senha-form' }, [
      criarFormSection({
        titulo: 'Nova senha',
        icone: 'chave',
        descricao: proprioUsuario
          ? 'A alteração invalida todas as suas sessões, inclusive esta. Após salvar, será necessário entrar novamente.'
          : 'A redefinição invalida todas as sessões deste funcionário. Informe a nova senha ao funcionário.',
        conteudo: formulario
      })
    ]),
    acoes: [
      {
        rotulo: 'Cancelar',
        variante: 'secundaria',
        aoAcionar: (contexto) => contexto.fechar()
      },
      {
        rotulo: 'Redefinir senha',
        variante: 'primaria',
        fecharAoAcionar: false,
        aoAcionar: (contexto) => salvar(contexto)
      }
    ]
  });

  formulario.addEventListener('submit', (evento) => {
    evento.preventDefault();
    const botao = modal.elemento.querySelector('.modal__rodape .btn--primary');
    if (botao) botao.click();
  });

  async function salvar(contexto) {
    contexto.limparErro();
    const senha = novaSenha.input.value;
    const erros = validarCampos({
      senha: {
        valor: senha,
        regras: [
          (valor) => String(valor ?? '').length > 0,
          (valor) => String(valor).length >= TAMANHO_MINIMO_SENHA
        ],
        mensagem: `Informe uma senha com no mínimo ${TAMANHO_MINIMO_SENHA} caracteres.`
      },
      confirmacao: {
        valor: confirmacao.input.value,
        regras: [
          (valor) => String(valor ?? '').length > 0,
          (valor) => valor === senha
        ],
        mensagem: 'A confirmação não confere com a nova senha.'
      }
    });
    const mensagem = Object.values(erros)[0];
    if (mensagem) {
      contexto.mostrarErro(mensagem);
      return false;
    }

    contexto.definirProcessando(true);
    try {
      await redefinirSenhaFuncionario(funcionario.id, senha);
    } catch (erro) {
      contexto.definirProcessando(false);
      contexto.mostrarErro(erro && erro.message
        ? erro.message
        : 'Não foi possível redefinir a senha.');
      return false;
    }

    contexto.fechar();
    if (proprioUsuario) {
      logoutLocal();
      registrarAviso('Sua senha foi redefinida e todas as suas sessões foram invalidadas. Entre novamente com a nova senha.');
      await navegar('/login', { substituir: true });
    } else if (aoSalvo) {
      await aoSalvo();
    }
    return false;
  }

  return modal;
}

function criarCampo(id, rotulo) {
  const input = el('input', {
    id,
    type: 'password',
    class: 'field__control',
    required: true,
    autocomplete: 'new-password',
    'data-autofocus': id === 'funcionario-senha-nova' ? '' : null
  });
  const campo = el('div', { class: 'field' }, [
    el('label', { class: 'field__label', for: id, text: rotulo + ' *' }),
    input,
    el('p', {
      class: 'field__hint',
      text: `Mínimo de ${TAMANHO_MINIMO_SENHA} caracteres.`
    })
  ]);
  return { campo, input };
}
