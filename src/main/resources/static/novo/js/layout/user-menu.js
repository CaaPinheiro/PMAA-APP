import { el } from '../shared/utils/dom.js';
import { roleLabel } from '../core/permissions.js';
import { APP_BASE } from '../core/config.js';
import { icone } from './icons.js';

/**
 * Menu do usuário no rodapé da sidebar: identificação, troca de senha e saída.
 * Fecha com Escape, clique fora ou quando o foco sai do menu; devolve o foco ao
 * gatilho quando fechado por teclado.
 *
 * @param {{ aoSair: () => void, aoAlterarSenha: () => void }} acoes
 */
export function criarMenuUsuario({ aoSair, aoAlterarSenha }) {
  const nome = el('span', { class: 'user-menu__name' });
  const papel = el('span', { class: 'user-menu__role' });
  const avatar = el('img', {
    class: 'user-menu__avatar',
    src: APP_BASE + '/assets/avatar/cat-avatar.svg',
    alt: '',
    'aria-hidden': 'true'
  });

  const itemSair = el(
    'button',
    {
      type: 'button',
      class: 'user-menu__item',
      role: 'menuitem',
      onclick: () => {
        fechar({ devolverFoco: false });
        aoSair();
      }
    },
    [
      el('span', { class: 'icone icone--sm', html: icone('sair') }),
      el('span', { text: 'Sair' })
    ]
  );

  const itemSenha = el(
    'button',
    {
      type: 'button',
      class: 'user-menu__item',
      role: 'menuitem',
      onclick: () => {
        fechar({ devolverFoco: false });
        aoAlterarSenha();
      }
    },
    [
      el('span', { class: 'icone icone--sm', html: icone('chave') }),
      el('span', { text: 'Trocar senha' })
    ]
  );

  const painel = el('div', { class: 'user-menu__panel', role: 'menu', id: 'user-menu-panel', hidden: true }, [
    itemSenha,
    itemSair
  ]);

  const gatilho = el(
    'button',
    {
      type: 'button',
      class: 'user-menu__trigger',
      'aria-haspopup': 'menu',
      'aria-expanded': 'false',
      'aria-controls': 'user-menu-panel',
      onclick: () => (aberto ? fechar({ devolverFoco: false }) : abrir())
    },
    [
      avatar,
      el('span', { class: 'user-menu__info' }, [nome, papel]),
      el('span', { class: 'icone icone--sm user-menu__chevron', html: icone('chevron') })
    ]
  );

  const elemento = el('div', { class: 'user-menu' }, [gatilho, painel]);

  let aberto = false;

  function definirAberto(valor) {
    aberto = valor;
    painel.hidden = !valor;
    gatilho.setAttribute('aria-expanded', String(valor));
  }

  function abrir({ focarUltimo = false } = {}) {
    definirAberto(true);
    (focarUltimo ? itemSair : itemSenha).focus();
  }

  function fechar({ devolverFoco = true } = {}) {
    if (!aberto) return;
    definirAberto(false);
    if (devolverFoco) gatilho.focus();
  }

  gatilho.addEventListener('keydown', (evento) => {
    if (evento.key === 'ArrowUp') {
      evento.preventDefault();
      abrir({ focarUltimo: true });
    } else if (evento.key === 'ArrowDown') {
      evento.preventDefault();
      abrir();
    }
  });

  painel.addEventListener('keydown', (evento) => {
    const itens = [itemSenha, itemSair];
    const indice = itens.indexOf(document.activeElement);

    if (evento.key === 'Escape') {
      evento.preventDefault();
      fechar();
    } else if (evento.key === 'ArrowDown') {
      evento.preventDefault();
      itens[(indice + 1) % itens.length].focus();
    } else if (evento.key === 'ArrowUp') {
      evento.preventDefault();
      itens[(indice - 1 + itens.length) % itens.length].focus();
    }
  });

  elemento.addEventListener('focusout', (evento) => {
    if (aberto && !elemento.contains(evento.relatedTarget)) {
      definirAberto(false);
    }
  });

  document.addEventListener('mousedown', (evento) => {
    if (aberto && !elemento.contains(evento.target)) {
      definirAberto(false);
    }
  });

  function definirUsuario(usuario) {
    const texto = (usuario && usuario.nome) || 'Usuário';
    const perfil = roleLabel(usuario);

    nome.textContent = texto;
    papel.textContent = perfil;
    gatilho.title = texto + ' — ' + perfil;
  }

  return { elemento, definirUsuario, fechar };
}
