import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import test from 'node:test';

globalThis.localStorage = {
  getItem: () => null
};

const {
  calcularSubtotalCentavos,
  calcularTotalCentavos,
  calcularTotalQuantidadeKg,
  formatarCentavosBRL,
  formatarPrecoBRL,
  formatarQuantidadeKg3,
  formatarTotalQuantidadeKg
} = await import(
  '../../main/resources/static/novo/js/features/recebimentos/notas-diarias/recebimentos.calculos.js'
);
const { criarRecebimento, listarRecebimentos } = await import(
  '../../main/resources/static/novo/js/features/recebimentos/notas-diarias/recebimentos.service.js'
);
const { mensagemDapVencida } = await import(
  '../../main/resources/static/novo/js/features/recebimentos/notas-diarias/recebimentos.dap.js'
);
const { prepararDadosComprovante } = await import(
  '../../main/resources/static/novo/js/features/recebimentos/notas-diarias/recebimentos.comprovante.js'
);

const diretorioFeature = new URL(
  '../../main/resources/static/novo/js/features/recebimentos/notas-diarias/',
  import.meta.url
);

test('quantidade 0,001 kg por R$ 5,00 arredonda HALF_UP para R$ 0,01', () => {
  const subtotal = calcularSubtotalCentavos('0.001', '5.00');
  assert.equal(subtotal, 1n);
  assert.equal(formatarCentavosBRL(subtotal), 'R$ 0,01');
});

test('dois subtotais de um centavo são somados somente depois do arredondamento', () => {
  const itens = [
    { quantidadeKg: '0.001', precoPraticado: '5.00' },
    { quantidadeKg: '0.001', precoPraticado: '5.00' }
  ];
  assert.deepEqual(itens.map((item) =>
    calcularSubtotalCentavos(item.quantidadeKg, item.precoPraticado)
  ), [1n, 1n]);
  assert.equal(calcularTotalCentavos(itens), 2n);
  assert.equal(formatarCentavosBRL(calcularTotalCentavos(itens)), 'R$ 0,02');
});

test('cálculo respeita HALF_UP, três casas de quantidade e duas casas de preço', () => {
  assert.equal(calcularSubtotalCentavos('0.005', '1.00'), 1n);
  assert.equal(calcularSubtotalCentavos('1.000', '2.35'), 235n);
  assert.equal(calcularTotalQuantidadeKg(['0.001', '0.005', '1.234']), 1.24);
  assert.equal(formatarCentavosBRL(235n), 'R$ 2,35');
});

test('formatação monetária usa BigInt e separadores brasileiros acima de Number.MAX_SAFE_INTEGER', () => {
  const centavos = 123456789n * 100n + 45n;
  assert.equal(formatarCentavosBRL(centavos), 'R$ 123.456.789,45');
  assert.equal(formatarCentavosBRL(Number.MAX_SAFE_INTEGER > 0
    ? 9007199254740991n
    : 0n), 'R$ 90.071.992.547.409,91');
});

test('quantidade e preço são apresentados com três e duas casas decimais', () => {
  assert.equal(formatarQuantidadeKg3('1234.5'), '1.234,500 kg');
  assert.equal(formatarQuantidadeKg3('0.001'), '0,001 kg');
  assert.equal(formatarTotalQuantidadeKg(['0.001', '0.005', '1.234']), '1,240 kg');
  assert.equal(formatarPrecoBRL('2.35'), 'R$ 2,35');
  assert.equal(formatarPrecoBRL('1234.5'), 'R$ 1.234,50');
});

test('formulário mostra a sessão como responsável e não pede nem envia funcionário', async () => {
  const [formulario, pagina] = await Promise.all([
    readFile(new URL('recebimentos.form.js', diretorioFeature), 'utf8'),
    readFile(new URL('recebimentos.page.js', diretorioFeature), 'utf8')
  ]);

  assert.match(pagina, /getCurrentUser\(\)/);
  assert.match(formulario, /usuario\s*&&\s*usuario\.nome/);
  assert.match(formulario, /usuário autenticado/);
  assert.doesNotMatch(formulario, /funcionarios|nota-responsavel|responsavel\.value/i);
  assert.doesNotMatch(formulario, /registradoPor/);
  assert.match(pagina, /criado\.registradoPor\.nome/);
});

test('POST envia o payload recebido sem acrescentar responsável', async () => {
  const fetchOriginal = globalThis.fetch;
  const criadoPelaApi = {
    id: 34,
    registradoPor: { id: 8, nome: 'Funcionária autenticada', cargo: 'Atendente' }
  };
  let requisicao;
  globalThis.fetch = async (url, opcoes) => {
    requisicao = { url, opcoes };
    return new Response(JSON.stringify(criadoPelaApi), {
      status: 201,
      headers: { 'Content-Type': 'application/json' }
    });
  };

  const payload = {
    agricultor: { id: 2 },
    dataEntrega: '2026-12-27',
    itens: [{ produto: { id: 7 }, quantidadeKg: 0.001 }]
  };
  try {
    assert.deepEqual(await criarRecebimento(payload), criadoPelaApi);
    assert.equal(requisicao.opcoes.method, 'POST');
    assert.deepEqual(JSON.parse(requisicao.opcoes.body), payload);
    assert.equal(Object.hasOwn(JSON.parse(requisicao.opcoes.body), 'registradoPor'), false);
  } finally {
    globalThis.fetch = fetchOriginal;
  }
});

test('detalhe usa o responsável e os valores retornados pelo backend', async () => {
  const detalhe = await readFile(new URL('recebimentos.detalhe.js', diretorioFeature), 'utf8');
  assert.match(detalhe, /const responsavel = recebimento\.registradoPor/);
  assert.match(detalhe, /item\.precoPraticado/);
  assert.match(detalhe, /calcularSubtotalCentavos/);
  assert.match(detalhe, /calcularTotalCentavos/);
});

test('formulário, detalhe e listagem usam o cálculo centralizado', async () => {
  const [itens, detalhe, pagina] = await Promise.all([
    readFile(new URL('recebimentos.itens.js', diretorioFeature), 'utf8'),
    readFile(new URL('recebimentos.detalhe.js', diretorioFeature), 'utf8'),
    readFile(new URL('recebimentos.page.js', diretorioFeature), 'utf8')
  ]);

  assert.match(itens, /calcularSubtotalCentavos/);
  assert.match(itens, /calcularTotalCentavos/);
  assert.match(detalhe, /calcularSubtotalCentavos/);
  assert.match(detalhe, /calcularTotalCentavos/);
  assert.match(pagina, /calcularTotalCentavos/);
});

test('aviso DAP aparece somente quando o DTO confirma vencimento', () => {
  assert.match(
    mensagemDapVencida({
      dapVencida: true,
      validadeDap: '2024-01-31',
      nome: 'Ana Agricultora'
    }),
    /DAP de Ana Agricultora está vencida desde 31\/01\/2024/
  );
  assert.equal(mensagemDapVencida({ dapVencida: false }), null);
  assert.equal(mensagemDapVencida({ validadeDap: '2020-01-01' }), null);
  assert.equal(mensagemDapVencida(null), null);
});

test('trocar agricultor atualiza o aviso sem converter ausência de validade em vencimento', async () => {
  const formulario = await readFile(new URL('recebimentos.form.js', diretorioFeature), 'utf8');
  const dap = await readFile(new URL('recebimentos.dap.js', diretorioFeature), 'utf8');
  const vencida = { id: 1, dapVencida: true };
  const valida = { id: 2, dapVencida: false };

  assert.equal(mensagemDapVencida(vencida) !== null, true);
  assert.equal(mensagemDapVencida(valida), null);
  assert.match(formulario, /addEventListener\('change', atualizarIdentificacao\)/);
  assert.match(formulario, /mensagemDapVencida\(selecionado\)/);
  assert.match(formulario, /avisoDap\.hidden = !aviso/);
  assert.match(dap, /agricultor\.dapVencida !== true/);
});

test('comprovante usa DTO persistido e cálculos compartilhados para itens e total', () => {
  const respostaApi = {
    id: 42,
    agricultor: {
      nome: 'Ana Agricultora',
      cpf: '12345678901',
      numeroDap: 'PA000123'
    },
    dataEntrega: '2026-12-27',
    registradoPor: { id: 8, nome: 'Responsável efetivo', cargo: 'Atendente' },
    itens: [
      {
        produto: { nome: 'Abóbora' },
        quantidadeKg: 0.001,
        precoPraticado: 5.00
      },
      {
        produto: { nome: 'Macaxeira' },
        quantidadeKg: 0.001,
        precoPraticado: 5.00
      }
    ]
  };

  const dados = prepararDadosComprovante(respostaApi);
  assert.equal(dados.id, respostaApi.id);
  assert.equal(dados.agricultor.nome, respostaApi.agricultor.nome);
  assert.equal(dados.agricultor.cpf, '123.456.789-01');
  assert.equal(dados.agricultor.numeroDap, respostaApi.agricultor.numeroDap);
  assert.equal(dados.registradoPor, respostaApi.registradoPor);
  assert.deepEqual(dados.itens.map((item) => item.quantidadeFormatada), ['0,001 kg', '0,001 kg']);
  assert.deepEqual(dados.itens.map((item) => item.valorUnitarioFormatado), ['R$ 5,00', 'R$ 5,00']);
  assert.deepEqual(dados.itens.map((item) => item.subtotalFormatado), ['R$ 0,01', 'R$ 0,01']);
  assert.equal(dados.totalQuantidadeFormatado, '0,002 kg');
  assert.equal(dados.totalValorFormatado, 'R$ 0,02');
});

test('listagem combina periodo mensal e busca textual na mesma consulta', async () => {
  const fetchOriginal = globalThis.fetch;
  let urlRequisitada = '';
  globalThis.fetch = async (url) => {
    urlRequisitada = String(url);
    return new Response(JSON.stringify({
      content: [],
      page: 0,
      size: 10,
      totalElements: 0,
      totalPages: 0
    }), {
      status: 200,
      headers: { 'Content-Type': 'application/json' }
    });
  };

  try {
    await listarRecebimentos({ mes: 5, ano: 2026, q: 'Maria' });
    const parametros = new URL(urlRequisitada, 'http://localhost').searchParams;

    assert.equal(parametros.get('mes'), '5');
    assert.equal(parametros.get('ano'), '2026');
    assert.equal(parametros.get('q'), 'Maria');
    assert.equal(parametros.has('dataInicial'), false);
    assert.equal(parametros.has('dataFinal'), false);
    assert.equal(parametros.has('agricultorId'), false);
  } finally {
    globalThis.fetch = fetchOriginal;
  }
});

test('detalhe disponibiliza o comprovante após cadastro e em consultas posteriores', async () => {
  const [detalhe, comprovante, pagina] = await Promise.all([
    readFile(new URL('recebimentos.detalhe.js', diretorioFeature), 'utf8'),
    readFile(new URL('recebimentos.comprovante.js', diretorioFeature), 'utf8'),
    readFile(new URL('recebimentos.page.js', diretorioFeature), 'utf8')
  ]);

  assert.match(detalhe, /abrirComprovanteRecebimento\(recebimento\)/);
  assert.match(detalhe, /rotulo: 'Comprovante'/);
  assert.match(pagina, /abrirDetalheRecebimento\(criado\)/);
  assert.match(comprovante, /textoOuTraco\(responsavel\.nome\)/);
  assert.match(comprovante, /aoAcionar: \(\) => window\.print\(\)/);
  assert.match(comprovante, /fecharAoAcionar: false/);
});

test('notas mensais reutilizam o filtro da Dashboard e atualizam o relatório ao trocar o período', async () => {
  const pagina = await readFile(new URL(
    '../../main/resources/static/novo/js/features/recebimentos/notas-mensais/notas-mensais.page.js',
    import.meta.url
  ), 'utf8');

  assert.match(pagina,
    /import \{ criarPeriodo \} from '\.\.\/\.\.\/dashboard\/dashboard\.periodo\.js'/);
  assert.match(pagina, /aoAplicar: \(\{ mes, ano \}\) => carregarRelatorio\(mes, ano\)/);
  assert.doesNotMatch(pagina, /Gerar relatório/);
  assert.match(pagina, /Imprimir \/ Salvar em PDF/);
});

test('serviço compartilhado centraliza a consulta de anos com recebimentos', async () => {
  const [compartilhado, notasMensaisServico, recebimentosServico] = await Promise.all([
    readFile(new URL(
      '../../main/resources/static/novo/js/shared/services/relatorios.service.js',
      import.meta.url
    ), 'utf8'),
    readFile(new URL(
      '../../main/resources/static/novo/js/features/recebimentos/notas-mensais/notas-mensais.service.js',
      import.meta.url
    ), 'utf8'),
    readFile(new URL(
      '../../main/resources/static/novo/js/features/recebimentos/notas-diarias/recebimentos.service.js',
      import.meta.url
    ), 'utf8')
  ]);

  assert.match(compartilhado, /apiGet\('\/relatorios\/entregas-agricultores\/anos'/);
  assert.match(compartilhado, /export function listarAnosComRecebimentos/);
  assert.doesNotMatch(notasMensaisServico, /entregas-agricultores\/anos/);
  assert.doesNotMatch(recebimentosServico, /entregas-agricultores\/anos/);
});

test('notas mensais e notas diárias consomem o serviço compartilhado de anos', async () => {
  const [notasMensais, recebimentos] = await Promise.all([
    readFile(new URL(
      '../../main/resources/static/novo/js/features/recebimentos/notas-mensais/notas-mensais.page.js',
      import.meta.url
    ), 'utf8'),
    readFile(new URL(
      '../../main/resources/static/novo/js/features/recebimentos/notas-diarias/recebimentos.page.js',
      import.meta.url
    ), 'utf8')
  ]);

  for (const pagina of [notasMensais, recebimentos]) {
    assert.match(pagina,
      /import \{ listarAnosComRecebimentos \} from '\.\.\/\.\.\/\.\.\/shared\/services\/relatorios\.service\.js'/);
    assert.match(pagina, /listarAnosComRecebimentos/);
    assert.match(pagina, /opcoesDeAno\(/);
    assert.match(pagina, /periodo\.definirOpcoesAno\(/);
    assert.doesNotMatch(pagina, /normalizarAnos\(/);
    assert.doesNotMatch(pagina, /ANO_MINIMO|ANO_MAXIMO|OPCOES_ANO/);
  }
  assert.match(notasMensais, /anos\.length === 0/);
});

test('dashboard e notas diárias carregam os anos disponíveis pela API', async () => {
  const [dashboardPage, dashboardService, diariasPage, diariasService] = await Promise.all([
    readFile(new URL(
      '../../main/resources/static/novo/js/features/dashboard/dashboard.page.js',
      import.meta.url
    ), 'utf8'),
    readFile(new URL(
      '../../main/resources/static/novo/js/features/dashboard/dashboard.service.js',
      import.meta.url
    ), 'utf8'),
    readFile(new URL(
      '../../main/resources/static/novo/js/features/recebimentos/notas-diarias/recebimentos.page.js',
      import.meta.url
    ), 'utf8'),
    readFile(new URL(
      '../../main/resources/static/novo/js/features/recebimentos/notas-diarias/recebimentos.service.js',
      import.meta.url
    ), 'utf8')
  ]);

  assert.match(dashboardService, /apiGet\('\/relatorios\/anos'/);
  assert.doesNotMatch(dashboardService, /entregas-agricultores\/anos/);
  assert.match(dashboardPage, /listarAnosDashboard/);
  assert.match(dashboardPage, /periodo\.definirOpcoesAno\(/);
  assert.match(dashboardPage, /opcoesAno: \[\]/);

  assert.match(diariasPage, /listarAnosComRecebimentos/);
  assert.match(diariasPage, /periodo\.definirOpcoesAno\(/);
  assert.match(diariasPage, /opcoesAno: \[\]/);
  assert.doesNotMatch(diariasService, /relatorios/);
});

test('normalizarAnos remove duplicados, ordena do mais recente e não descarta anos válidos', async () => {
  const { normalizarAnos, opcoesDeAno } = await import(
    '../../main/resources/static/novo/js/shared/utils/dates.js'
  );

  assert.deepEqual(normalizarAnos(['2024', 2026, 2024, '2025', 1999, 2101]),
    [2101, 2026, 2025, 2024, 1999]);
  assert.deepEqual(normalizarAnos([null, 'abc', -1, 0]), []);
  assert.deepEqual(normalizarAnos([]), []);
  assert.deepEqual(normalizarAnos(null), []);
  assert.deepEqual(opcoesDeAno([]), []);
  assert.deepEqual(opcoesDeAno(['2025', 2025, 2024]), [
    { valor: '2025', rotulo: '2025' },
    { valor: '2024', rotulo: '2024' }
  ]);
});
