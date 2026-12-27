import { definirHandlerSessaoExpirada } from './core/api-client.js';
import { logout, logoutLocal, registrarAviso } from './core/auth.js';
import { MENSAGENS } from './core/config.js';
import { ROLES } from './core/permissions.js';
import {
  caminhoAtual,
  definirHandlerAcessoNegado,
  definirRenderizador,
  definirRotaNaoEncontrada,
  definirRotas,
  iniciarRoteador,
  navegar
} from './core/router.js';
import { el, substituirConteudo } from './shared/utils/dom.js';
import { criarAppShell } from './layout/app-shell.js';
import { renderizarLogin } from './features/auth/login.page.js';
import { renderizarDashboard } from './features/dashboard/dashboard.page.js';
import { renderizarNaoEncontrada } from './features/not-found/not-found.page.js';
import { renderizarAgricultores } from './features/agricultores/agricultores.page.js';
import { renderizarProdutos } from './features/produtos/produtos.page.js';
import { renderizarBeneficiarios } from './features/beneficiarios/beneficiarios.page.js';
import { renderizarRecebimentos } from './features/recebimentos/notas-diarias/recebimentos.page.js';
import { renderizarNotasMensais } from './features/recebimentos/notas-mensais/notas-mensais.page.js';
import { renderizarEntregasCesta } from './features/entregas/notas-diarias/entregas-cesta.page.js';
import { renderizarNotasMensaisDistribuicao } from './features/entregas/notas-mensais/notas-mensais.page.js';
import { renderizarFuncionarios } from './features/funcionarios/funcionarios.page.js';
import { renderizarSaldos } from './features/saldos/saldos.page.js';
import { renderizarPagamentos } from './features/saldos/pagamentos.page.js';
import { abrirTrocaDeSenha } from './features/auth/change-password.modal.js';
import { mostrarToast } from './shared/components/toast.js';

const raiz = document.getElementById('app-root');

/** Instância única do shell; reaproveitada entre login e navegação. */
let shell = null;

const ROTAS = [
  { caminho: '/', redirecionar: '/dashboard' },
  {
    caminho: '/login',
    publica: true,
    redirecionarSeAutenticado: true,
    titulo: 'Entrar',
    renderizar: renderizarLogin
  },
  { caminho: '/dashboard', titulo: 'Dashboard', renderizar: renderizarDashboard },
  {
    caminho: '/agricultores',
    titulo: 'Agricultores',
    renderizar: renderizarAgricultores
  },
  {
    caminho: '/produtos',
    titulo: 'Produtos',
    renderizar: renderizarProdutos
  },
  {
    caminho: '/beneficiarios',
    titulo: 'Beneficiários',
    renderizar: renderizarBeneficiarios
  },
  {
    caminho: '/funcionarios',
    titulo: 'Funcionários',
    papeis: [ROLES.ADMINISTRADOR],
    renderizar: renderizarFuncionarios
  },
  {
    caminho: '/saldos',
    titulo: 'Saldo mensal',
    papeis: [ROLES.ADMINISTRADOR],
    renderizar: renderizarSaldos
  },
  {
    caminho: '/pagamentos',
    titulo: 'Pagamentos',
    papeis: [ROLES.ADMINISTRADOR],
    renderizar: renderizarPagamentos
  },
  {
    caminho: '/recebimentos/notas-diarias',
    titulo: 'Recebimentos',
    renderizar: renderizarRecebimentos
  },
  {
    caminho: '/recebimentos/notas-mensais',
    titulo: 'Recebimentos',
    renderizar: renderizarNotasMensais
  },
  {
    caminho: '/entregas/notas-diarias',
    titulo: 'Entregas',
    renderizar: renderizarEntregasCesta
  },
  {
    caminho: '/entregas/notas-mensais',
    titulo: 'Entregas',
    renderizar: renderizarNotasMensaisDistribuicao
  }
];

/**
 * Invalida a sessão no servidor ao sair voluntariamente, ou apenas limpa o
 * estado local quando o backend já rejeitou o token.
 *
 * @param {string|null} [aviso] mensagem exibida na tela de login
 */
async function encerrarSessao(aviso = null, sessaoJaInvalida = false) {
  if (sessaoJaInvalida) {
    logoutLocal();
  } else if (!(await logout())) {
    aviso = aviso || MENSAGENS.sessaoExpirada;
  }
  if (aviso) registrarAviso(aviso);
  if (shell) shell.sairDaTela();
  if (caminhoAtual() !== '/login') {
    navegar('/login', { substituir: true });
  }
}

const sair = () => encerrarSessao().catch(() => {
  mostrarToast('Não foi possível encerrar a sessão no servidor. Verifique a conexão e tente novamente.', {
    tipo: 'erro'
  });
});

function shellAtual() {
  if (!shell) shell = criarAppShell({ aoSair: sair, aoAlterarSenha: abrirTrocaDeSenha });
  return shell;
}

async function renderizar(rota, contexto) {
  if (!rota) return;

  if (rota.caminho === '/login') {
    if (shell) shell.sairDaTela();
    substituirConteudo(raiz, rota.renderizar(contexto));
    return;
  }

  const atual = shellAtual();

  if (raiz.firstChild !== atual.elemento) {
    substituirConteudo(raiz, atual.elemento);
  }

  atual.definirUsuario(contexto.usuario);
  atual.definirAtivo(contexto.caminho);
  atual.definirConteudo(rota.renderizar(contexto));
}

definirHandlerSessaoExpirada(() => encerrarSessao(MENSAGENS.sessaoExpirada, true));

definirHandlerAcessoNegado(() => {
  mostrarToast('Você não tem permissão para acessar esta página.', { tipo: 'erro' });
});

definirRotas(ROTAS);
definirRotaNaoEncontrada({
  titulo: 'Página não encontrada',
  renderizar: renderizarNaoEncontrada
});
definirRenderizador(renderizar);

iniciarRoteador().catch((erro) => {
  console.error('Falha ao iniciar a aplicação', erro);
  substituirConteudo(
    raiz,
    el('div', { class: 'alert alert--error', role: 'alert', text: 'Não foi possível carregar a aplicação.' })
  );
});
