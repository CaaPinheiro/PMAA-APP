import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import test from 'node:test';

const {
  quantidadeCestasValida,
  validarDataEntrega
} = await import(
  '../../main/resources/static/novo/js/features/entregas/notas-diarias/entregas-cesta.form.js'
);
const formulario = await readFile(
  new URL(
    '../../main/resources/static/novo/js/features/entregas/notas-diarias/entregas-cesta.form.js',
    import.meta.url
  ),
  'utf8'
);

test('quantidade de cestas aceita somente inteiros positivos até o limite de Integer', () => {
  for (const valor of [null, undefined, '', '0', '-1', '1.5', '1e3', '2147483648']) {
    assert.equal(quantidadeCestasValida(valor), false, `valor inválido: ${valor}`);
  }

  for (const valor of ['1', '25', '2147483647']) {
    assert.equal(quantidadeCestasValida(valor), true, `valor válido: ${valor}`);
  }
});

test('campo de quantidade é obrigatório, inteiro e limitado ao máximo aceito pelo backend', () => {
  assert.match(formulario, /type: 'number',[\s\S]*?min: '1',[\s\S]*?max: '2147483647',[\s\S]*?step: '1',[\s\S]*?required: true/);
  assert.match(formulario, /Informe uma quantidade inteira de cestas entre 1 e 2\.147\.483\.647\./);
});

test('data obrigatória aceita passado e hoje, mas rejeita futuro', () => {
  const hoje = '2026-12-27';
  assert.equal(validarDataEntrega('', hoje), 'Informe a data da entrega.');
  assert.equal(validarDataEntrega(null, hoje), 'Informe a data da entrega.');
  assert.equal(validarDataEntrega('2026-12-26', hoje), null);
  assert.equal(validarDataEntrega(hoje, hoje), null);
  assert.equal(validarDataEntrega('2026-12-28', hoje), 'Informe uma data válida, até hoje.');
});

test('campo de data tem max igual a hoje e atualiza o limite ao validar', () => {
  assert.match(formulario, /type: 'date',[\s\S]*?max: hoje,[\s\S]*?required: true/);
  assert.match(formulario, /const dataHoje = paraISO\(new Date\(\)\);[\s\S]*?data\.max = dataHoje/);
});
