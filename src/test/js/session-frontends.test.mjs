import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import test from 'node:test';
import vm from 'node:vm';

class MemoryStorage {
  #values = new Map();

  getItem(key) {
    return this.#values.has(key) ? this.#values.get(key) : null;
  }

  setItem(key, value) {
    this.#values.set(key, String(value));
  }

  removeItem(key) {
    this.#values.delete(key);
  }
}

let tokenSequence = 0;

function activeToken() {
  tokenSequence += 1;
  const payload = Buffer.from(JSON.stringify({
    exp: Math.floor(Date.now() / 1000) + 3600,
    nonce: tokenSequence
  }))
    .toString('base64url');
  return `e30.${payload}.signature`;
}

test('SPA restaura os dados de apresentação atuais recebidos de /me', async () => {
  globalThis.localStorage = new MemoryStorage();
  localStorage.setItem('integrapmaa_token', activeToken());
  localStorage.setItem('integrapmaa_usuario', JSON.stringify({
    id: 12, nome: 'Antigo', papel: 'ADMINISTRADOR'
  }));
  let requisicao;
  globalThis.fetch = async (url, options) => {
    requisicao = { url, options };
    return new Response(JSON.stringify({
      id: 12, nome: 'Atualizado', cargo: 'Atendente', papel: 'FUNCIONARIO'
    }), { status: 200, headers: { 'Content-Type': 'application/json' } });
  };

  const { restaurarSessao } = await import('../../main/resources/static/novo/js/core/auth.js');
  assert.deepEqual(await restaurarSessao(), {
    id: 12, nome: 'Atualizado', cargo: 'Atendente', papel: 'FUNCIONARIO'
  });
  assert.equal(requisicao.url, '/api/auth/me');
  assert.equal(requisicao.options.headers.Authorization, `Bearer ${localStorage.getItem('integrapmaa_token')}`);
  assert.equal(JSON.parse(localStorage.getItem('integrapmaa_usuario')).papel, 'FUNCIONARIO');
});

test('SPA limpa a sessão local quando /me rejeita um token revogado', async () => {
  globalThis.localStorage = new MemoryStorage();
  localStorage.setItem('integrapmaa_token', activeToken());
  localStorage.setItem('integrapmaa_usuario', JSON.stringify({ id: 12, nome: 'Usuário', papel: 'ADMINISTRADOR' }));
  globalThis.fetch = async () => new Response('{"mensagem":"Sessao invalida"}', { status: 401 });

  const { restaurarSessao } = await import('../../main/resources/static/novo/js/core/auth.js');
  assert.equal(await restaurarSessao(), null);
  assert.equal(localStorage.getItem('integrapmaa_token'), null);
  assert.equal(localStorage.getItem('integrapmaa_usuario'), null);
});

test('SPA chama logout do servidor antes de limpar a sessão local', async () => {
  globalThis.localStorage = new MemoryStorage();
  const token = activeToken();
  localStorage.setItem('integrapmaa_token', token);
  localStorage.setItem('integrapmaa_usuario', JSON.stringify({ id: 12, nome: 'Usuário', papel: 'FUNCIONARIO' }));
  let requisicao;
  globalThis.fetch = async (url, options) => {
    requisicao = { url, options, tokenPresenteDuranteFetch: localStorage.getItem('integrapmaa_token') };
    return new Response('{"mensagem":"ok"}', { status: 200 });
  };

  const { logout } = await import('../../main/resources/static/novo/js/core/auth.js');
  assert.equal(await logout(), true);
  assert.equal(requisicao.url, '/api/auth/logout');
  assert.equal(requisicao.options.headers.Authorization, `Bearer ${token}`);
  assert.equal(requisicao.tokenPresenteDuranteFetch, token);
  assert.equal(localStorage.getItem('integrapmaa_token'), null);
  assert.equal(localStorage.getItem('integrapmaa_usuario'), null);
});

test('SPA limpa a sessão se o logout informar que o token já foi revogado', async () => {
  globalThis.localStorage = new MemoryStorage();
  localStorage.setItem('integrapmaa_token', activeToken());
  localStorage.setItem('integrapmaa_usuario', JSON.stringify({ id: 12, nome: 'Usuário', papel: 'FUNCIONARIO' }));
  globalThis.fetch = async () => new Response('{"mensagem":"Sessao invalida"}', { status: 401 });

  const { logout } = await import('../../main/resources/static/novo/js/core/auth.js');
  assert.equal(await logout(), false);
  assert.equal(localStorage.getItem('integrapmaa_token'), null);
  assert.equal(localStorage.getItem('integrapmaa_usuario'), null);
});

test('SPA preserva dados e sinaliza falha de rede no logout', async () => {
  globalThis.localStorage = new MemoryStorage();
  const token = activeToken();
  localStorage.setItem('integrapmaa_token', token);
  localStorage.setItem('integrapmaa_usuario', JSON.stringify({ id: 12, nome: 'Usuário', papel: 'FUNCIONARIO' }));
  globalThis.fetch = async () => {
    throw new TypeError('offline');
  };

  const { logout } = await import('../../main/resources/static/novo/js/core/auth.js');
  await assert.rejects(logout(), /Não foi possível falar com o servidor/);
  assert.equal(localStorage.getItem('integrapmaa_token'), token);
  assert.ok(localStorage.getItem('integrapmaa_usuario'));
});

test('legado valida /me antes de exibir a sessão e atualiza o perfil armazenado', async () => {
  const apiSource = await readFile(new URL('../../main/resources/static/js/api.js', import.meta.url), 'utf8');
  const authSource = await readFile(new URL('../../main/resources/static/js/auth.js', import.meta.url), 'utf8');
  const local = new MemoryStorage();
  local.setItem('integrapmaa_token', activeToken());
  local.setItem('integrapmaa_usuario', JSON.stringify({ id: 12, nome: 'Antigo', papel: 'ADMINISTRADOR' }));
  let ready;
  let displayed = false;
  const elements = new Map([
    ['tela-login', { style: {} }],
    ['app', { style: {} }],
    ['sidebar-usuario', { innerHTML: '' }],
    ['nav-admin', { style: {} }],
    ['login-erro', { textContent: '', style: {} }]
  ]);
  const context = vm.createContext({
    localStorage: local,
    sessionStorage: new MemoryStorage(),
    document: {
      addEventListener: (_event, callback) => { ready = callback; },
      getElementById: (id) => elements.get(id)
    },
    location: { reload() {} },
    fetch: async (url) => {
      assert.equal(url, '/api/auth/me');
      return new Response(JSON.stringify({
        id: 12, nome: 'Atualizado', cargo: 'Atendente', papel: 'FUNCIONARIO'
      }), { status: 200 });
    },
    navegar: () => { displayed = true; },
    escapar: (value) => String(value),
    toast() {}
  });

  vm.runInContext(apiSource, context);
  vm.runInContext(authSource, context);
  await ready();
  assert.equal(displayed, true);
  assert.equal(JSON.parse(local.getItem('integrapmaa_usuario')).papel, 'FUNCIONARIO');
});

test('legado limpa e mantém o usuário na tela de login quando /me retorna 401', async () => {
  const apiSource = await readFile(new URL('../../main/resources/static/js/api.js', import.meta.url), 'utf8');
  const authSource = await readFile(new URL('../../main/resources/static/js/auth.js', import.meta.url), 'utf8');
  const local = new MemoryStorage();
  local.setItem('integrapmaa_token', activeToken());
  local.setItem('integrapmaa_usuario', JSON.stringify({ id: 12, nome: 'Antigo', papel: 'ADMINISTRADOR' }));
  let ready;
  const loginError = { textContent: '', style: {} };
  const context = vm.createContext({
    localStorage: local,
    sessionStorage: new MemoryStorage(),
    document: {
      addEventListener: (_event, callback) => { ready = callback; },
      getElementById: () => loginError
    },
    location: { reload() {} },
    fetch: async () => new Response('{"mensagem":"Sessao invalida"}', { status: 401 }),
    toast() {}
  });

  vm.runInContext(apiSource, context);
  vm.runInContext(authSource, context);
  await ready();
  assert.equal(local.getItem('integrapmaa_token'), null);
  assert.equal(local.getItem('integrapmaa_usuario'), null);
  assert.match(loginError.textContent, /sessao expirou/i);
  assert.equal(loginError.style.display, 'block');
});

test('legado não limpa a sessão nem confirma logout quando a API está indisponível', async () => {
  const apiSource = await readFile(new URL('../../main/resources/static/js/api.js', import.meta.url), 'utf8');
  const authSource = await readFile(new URL('../../main/resources/static/js/auth.js', import.meta.url), 'utf8');
  const local = new MemoryStorage();
  const token = activeToken();
  local.setItem('integrapmaa_token', token);
  local.setItem('integrapmaa_usuario', JSON.stringify({ id: 12, nome: 'Usuário', papel: 'FUNCIONARIO' }));
  let toastMessage = '';
  const context = vm.createContext({
    localStorage: local,
    sessionStorage: new MemoryStorage(),
    document: { addEventListener() {} },
    location: { reload() {} },
    fetch: async () => { throw new TypeError('offline'); },
    toast: (message) => { toastMessage = message; }
  });

  vm.runInContext(apiSource, context);
  vm.runInContext(authSource, context);
  await vm.runInContext('sair()', context);
  assert.equal(local.getItem('integrapmaa_token'), token);
  assert.ok(local.getItem('integrapmaa_usuario'));
  assert.match(toastMessage, /Nao foi possivel encerrar/);
});

test('legado limpa a sessão quando o logout rejeita um token já revogado', async () => {
  const apiSource = await readFile(new URL('../../main/resources/static/js/api.js', import.meta.url), 'utf8');
  const authSource = await readFile(new URL('../../main/resources/static/js/auth.js', import.meta.url), 'utf8');
  const local = new MemoryStorage();
  local.setItem('integrapmaa_token', activeToken());
  local.setItem('integrapmaa_usuario', JSON.stringify({ id: 12, nome: 'Usuário', papel: 'FUNCIONARIO' }));
  let recarregou = false;
  const context = vm.createContext({
    localStorage: local,
    sessionStorage: new MemoryStorage(),
    document: { addEventListener() {} },
    location: { reload: () => { recarregou = true; } },
    fetch: async () => new Response('{"mensagem":"Sessao invalida"}', { status: 401 }),
    toast() {}
  });

  vm.runInContext(apiSource, context);
  vm.runInContext(authSource, context);
  await vm.runInContext('sair()', context);
  assert.equal(local.getItem('integrapmaa_token'), null);
  assert.equal(local.getItem('integrapmaa_usuario'), null);
  assert.equal(recarregou, true);
});
