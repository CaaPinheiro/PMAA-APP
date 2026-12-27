import { el } from '../../shared/utils/dom.js';
import { abrirModal } from '../../shared/components/modal.js';
import { mostrarToast } from '../../shared/components/toast.js';
import { changePassword, logoutLocal, registrarAviso } from '../../core/auth.js';
import { navegar } from '../../core/router.js';

const TAMANHO_MINIMO = 6;

/**
 * Troca de senha do próprio usuário (`POST /api/auth/trocar-senha`).
 * O modal permanece aberto quando o backend recusa a senha atual, permitindo
 * nova tentativa sem perder o que foi digitado.
 */
export function abrirTrocaDeSenha() {
  const atual = criarCampo({
    id: 'senha-atual',
    rotulo: 'Senha atual',
    autocomplete: 'current-password'
  });

  const nova = criarCampo({
    id: 'senha-nova',
    rotulo: 'Nova senha',
    autocomplete: 'new-password',
    dica: `Mínimo de ${TAMANHO_MINIMO} caracteres.`
  });

  const confirmacao = criarCampo({
    id: 'senha-confirmacao',
    rotulo: 'Confirmar nova senha',
    autocomplete: 'new-password'
  });

  const formulario = el('form', { class: 'form-stack', novalidate: true }, [
    atual.campo,
    nova.campo,
    confirmacao.campo
  ]);

  const modal = abrirModal({
    titulo: 'Trocar minha senha',
    descricao: 'A senha é usada no próximo acesso ao sistema.',
    conteudo: formulario,
    acoes: [
      { rotulo: 'Cancelar', variante: 'secundaria', aoAcionar: (contexto) => contexto.fechar() },
      {
        rotulo: 'Salvar',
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
    limparErros();

    if (!validar()) return false;
    contexto.definirProcessando(true);

    try {
      await changePassword(atual.input.value, nova.input.value);
      logoutLocal();
      registrarAviso('Senha alterada. Entre novamente com sua nova senha.');
      contexto.fechar();
      await navegar('/login', { substituir: true });
    } catch (erro) {
      contexto.definirProcessando(false);
      contexto.mostrarErro(
        (erro && erro.message) || 'Não foi possível alterar a senha. Tente novamente.'
      );
    }
  }

  function limparErros() {
    [atual, nova, confirmacao].forEach((campo) => {
      campo.erro.hidden = true;
      campo.erro.textContent = '';
      campo.input.removeAttribute('aria-invalid');
    });
  }

  function validar() {
    let valido = true;

    if (!atual.input.value) {
      marcarErro(atual, 'Informe a senha atual.');
      valido = false;
    }

    if (!nova.input.value) {
      marcarErro(nova, 'Informe a nova senha.');
      valido = false;
    } else if (nova.input.value.length < TAMANHO_MINIMO) {
      marcarErro(nova, `A nova senha deve ter no mínimo ${TAMANHO_MINIMO} caracteres.`);
      valido = false;
    }

    if (!confirmacao.input.value) {
      marcarErro(confirmacao, 'Confirme a nova senha.');
      valido = false;
    } else if (confirmacao.input.value !== nova.input.value) {
      marcarErro(confirmacao, 'A confirmação não confere com a nova senha.');
      valido = false;
    }

    if (!valido) {
      const primeiro = [atual, nova, confirmacao].find((campo) => !campo.erro.hidden);
      if (primeiro) primeiro.input.focus();
    }

    return valido;
  }

  return modal;
}

function criarCampo({ id, rotulo, autocomplete, dica = null }) {
  const input = el('input', {
    id,
    class: 'field__control',
    type: 'password',
    autocomplete,
    required: true,
    'data-autofocus': id === 'senha-atual' ? '' : null
  });

  const erro = el('p', { class: 'field__error', id: `${id}-erro`, hidden: true });

  input.setAttribute('aria-describedby', `${id}-erro`);

  const campo = el('div', { class: 'field' }, [
    el('label', { class: 'field__label', for: id, text: rotulo }),
    input,
    dica ? el('p', { class: 'field__hint', text: dica }) : null,
    erro
  ]);

  return { campo, input, erro };
}

function marcarErro(campo, mensagem) {
  campo.erro.textContent = mensagem;
  campo.erro.hidden = false;
  campo.input.setAttribute('aria-invalid', 'true');
}
