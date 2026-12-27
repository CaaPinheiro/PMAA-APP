import assert from 'node:assert/strict';
import test from 'node:test';

globalThis.localStorage = {
  getItem: () => null
};

const { autorizarSaldo, cancelarPagamento } = await import(
  '../../main/resources/static/novo/js/features/saldos/saldos.service.js'
);

test('autoriza saldo usando o contrato existente e retorna o snapshot da API', async () => {
  const requisicaoOriginal = globalThis.fetch;
  let requisicao;
  globalThis.fetch = async (url, opcoes) => {
    requisicao = { url, opcoes };
    return new Response(JSON.stringify({ id: 31, valorTotal: 24.5 }), {
      status: 201,
      headers: { 'Content-Type': 'application/json' }
    });
  };

  try {
    assert.deepEqual(await autorizarSaldo('12', '5', '2026'), { id: 31, valorTotal: 24.5 });
    assert.equal(requisicao.url, '/api/pagamentos/autorizar');
    assert.equal(requisicao.opcoes.method, 'POST');
    assert.deepEqual(JSON.parse(requisicao.opcoes.body), {
      agricultorId: 12,
      mes: 5,
      ano: 2026
    });
  } finally {
    globalThis.fetch = requisicaoOriginal;
  }
});

test('cancela autorização pelo id e aceita a resposta HTTP 204', async () => {
  const requisicaoOriginal = globalThis.fetch;
  let requisicao;
  globalThis.fetch = async (url, opcoes) => {
    requisicao = { url, opcoes };
    return new Response(null, { status: 204 });
  };

  try {
    assert.equal(await cancelarPagamento(31), null);
    assert.equal(requisicao.url, '/api/pagamentos/31');
    assert.equal(requisicao.opcoes.method, 'DELETE');
  } finally {
    globalThis.fetch = requisicaoOriginal;
  }
});
