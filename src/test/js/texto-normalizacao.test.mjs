import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import test from 'node:test';

const { normalizarTexto } = await import(
  '../../main/resources/static/novo/js/shared/utils/texto.js'
);

test('remove diacríticos e converte para minúsculas no padrão pt-BR', () => {
  assert.equal(normalizarTexto('João Conceição'), 'joao conceicao');
  assert.equal(normalizarTexto('ÁÉÍÓÚ Ç Ã Õ'), 'aeiou c a o');
  assert.equal(normalizarTexto('MARIA'), 'maria');
});

test('trata valores nulos, indefinidos e vazios como string vazia', () => {
  assert.equal(normalizarTexto(null), '');
  assert.equal(normalizarTexto(undefined), '');
  assert.equal(normalizarTexto(''), '');
});

test('mantém a conversão de outros tipos para texto', () => {
  assert.equal(normalizarTexto(123), '123');
  assert.equal(normalizarTexto('  Nome  '), '  nome  ');
});

test('páginas de beneficiários e funcionários usam o utilitário compartilhado', async () => {
  const paginas = [
    '../../main/resources/static/novo/js/features/beneficiarios/beneficiarios.page.js',
    '../../main/resources/static/novo/js/features/funcionarios/funcionarios.page.js'
  ];

  for (const pagina of paginas) {
    const fonte = await readFile(new URL(pagina, import.meta.url), 'utf8');
    assert.match(fonte, /import \{ normalizarTexto \} from '\.\.\/\.\.\/shared\/utils\/texto\.js';/);
    assert.doesNotMatch(fonte, /function normalizar\(/);
  }
});
