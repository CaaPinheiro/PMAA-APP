import assert from 'node:assert/strict';
import test from 'node:test';

globalThis.localStorage = { getItem: () => null };

const { listarEntregasCesta, TAMANHO_PAGINA } = await import(
  '../../main/resources/static/novo/js/features/entregas/notas-diarias/entregas-cesta.service.js'
);
const { criarPagination } = await import(
  '../../main/resources/static/novo/js/shared/components/pagination.js'
);

class ElementoFalso {
  constructor(tag) {
    this.tagName = tag.toUpperCase();
    this.children = [];
    this.listeners = {};
    this.attributes = {};
    this.value = '';
  }

  appendChild(child) {
    this.children.push(child);
    return child;
  }

  addEventListener(evento, listener) {
    this.listeners[evento] = listener;
  }

  setAttribute(nome, valor) {
    this.attributes[nome] = valor;
  }

  set innerHTML(valor) {
    this.children = [];
    this._innerHTML = valor;
  }

  get innerHTML() {
    return this._innerHTML || '';
  }

  get firstChild() {
    return this.children[0] || null;
  }

  removeChild(child) {
    this.children.splice(this.children.indexOf(child), 1);
  }

  find(predicate) {
    if (predicate(this)) return this;
    for (const child of this.children) {
      const encontrado = child.find(predicate);
      if (encontrado) return encontrado;
    }
    return null;
  }
}

globalThis.document = {
  createElement: (tag) => new ElementoFalso(tag)
};

test('service envia paginação, busca e beneficiário sem carregar páginas extras', async () => {
  const fetchOriginal = globalThis.fetch;
  let chamadas = 0;
  let url;
  globalThis.fetch = async (destino) => {
    chamadas += 1;
    url = new URL(destino, 'http://localhost');
    return new Response(JSON.stringify({
      content: [],
      page: 2,
      size: 20,
      totalElements: 41,
      totalPages: 3,
      first: false,
      last: true
    }), { headers: { 'Content-Type': 'application/json' } });
  };

  try {
    const resposta = await listarEntregasCesta({
      beneficiarioId: 12,
      q: ' entidade ',
      page: 2,
      size: 20
    });
    assert.equal(TAMANHO_PAGINA, 10);
    assert.equal(chamadas, 1);
    assert.equal(url.pathname, '/api/entregas-cesta');
    assert.equal(url.searchParams.get('beneficiarioId'), '12');
    assert.equal(url.searchParams.get('q'), 'entidade');
    assert.equal(url.searchParams.get('page'), '2');
    assert.equal(url.searchParams.get('size'), '20');
    assert.equal(resposta.last, true);
  } finally {
    globalThis.fetch = fetchOriginal;
  }
});

test('componente de paginação informa páginas e mudanças no tamanho escolhido', () => {
  const paginas = [];
  const tamanhos = [];
  const paginacao = criarPagination({
    pagina: 0,
    totalPaginas: 3,
    totalElementos: 25,
    tamanho: 10,
    tamanhos: [10, 20, 50, 100],
    aoMudar: (pagina) => paginas.push(pagina),
    aoMudarTamanho: (tamanho) => tamanhos.push(tamanho)
  });

  const seletor = paginacao.elemento.find((node) => node.tagName === 'SELECT');
  assert.ok(seletor);
  seletor.value = '20';
  seletor.listeners.change({ currentTarget: seletor });
  assert.deepEqual(tamanhos, [20]);

  const botaoProxima = paginacao.elemento.find(
    (node) => node.attributes['aria-label'] === 'Próxima página'
  );
  botaoProxima.listeners.click();
  assert.deepEqual(paginas, [1]);

  paginacao.atualizar({ pagina: 1, totalPaginas: 2, totalElementos: 25, tamanho: 20 });
  assert.equal(
    paginacao.elemento.find((node) => node.textContent === 'Página 2 de 2').textContent,
    'Página 2 de 2'
  );
});

test('consumidores da página mantêm busca paginada, ajuste da última página e detalhe sob demanda', async () => {
  const [pagina, legado] = await Promise.all([
    import('node:fs/promises').then(({ readFile }) => readFile(
      new URL('../../main/resources/static/novo/js/features/entregas/notas-diarias/entregas-cesta.page.js', import.meta.url),
      'utf8'
    )),
    import('node:fs/promises').then(({ readFile }) => readFile(
      new URL('../../main/resources/static/js/entregas-cesta.js', import.meta.url),
      'utf8'
    ))
  ]);

  assert.match(pagina, /estado\.page = 0/);
  assert.match(pagina, /estado\.size = tamanho/);
  assert.match(pagina, /resultado\.totalPages - 1/);
  assert.match(pagina, /estado\.ultimoTamanho <= 1/);
  assert.match(pagina, /buscarEntregaCesta\(linha\.id\)/);
  assert.match(legado, /page: String\(paginaEntregasCesta\)/);
  assert.match(legado, /resultado\.content/);
  assert.match(legado, /paginaEntregasCesta -= 1/);
  assert.match(legado, /apiGet\('\/api\/entregas-cesta\/' \+ id\)/);
});
