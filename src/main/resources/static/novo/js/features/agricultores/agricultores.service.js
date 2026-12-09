import { apiGet, apiPost, apiPut, apiDelete } from '../../core/api-client.js';

/** Página padrão da listagem de Agricultores. */
export const TAMANHO_PAGINA = 10;

/** Tamanho usado ao agregar todas as páginas em seletores. */
const TAMANHO_AGREGACAO = 100;

/**
 * Consulta paginada de agricultores ativos. O backend aplica pesquisa,
 * ordenação e paginação; este serviço apenas monta a query e delega ao
 * `api-client` (autenticação e tratamento de sessão centralizados).
 *
 * @param {{
 *   q?: string,
 *   page?: number, size?: number, sort?: string, direction?: 'asc'|'desc',
 *   signal?: AbortSignal
 * }} [opcoes]
 * @returns {Promise<{ content: object[], page: number, size: number,
 *   totalElements: number, totalPages: number, first: boolean, last: boolean }>}
 */
export function listarAgricultores({
  q = '',
  page = 0,
  size = TAMANHO_PAGINA,
  sort = 'nome',
  direction = 'asc',
  signal
} = {}) {
  const parametros = new URLSearchParams({
    page: String(page),
    size: String(size),
    sort,
    direction: String(direction).toUpperCase()
  });

  const termo = (q || '').trim();

  if (termo) parametros.set('q', termo);

  return apiGet('/agricultores?' + parametros.toString(), { signal });
}

/**
 * Percorre todas as páginas e devolve a lista agregada de agricultores ativos.
 *
 * @param {{ signal?: AbortSignal }} [opcoes]
 * @returns {Promise<object[]>}
 */
export async function listarTodosAgricultores({ signal } = {}) {
  const coletados = [];
  let pagina = 0;

  while (true) {
    const resposta = await listarAgricultores({
      page: pagina,
      size: TAMANHO_AGREGACAO,
      sort: 'nome',
      direction: 'asc',
      signal
    });
    const conteudo = Array.isArray(resposta.content) ? resposta.content : [];
    coletados.push(...conteudo);

    const totalPaginas = resposta.totalPages || 0;
    if (conteudo.length === 0 || resposta.last || totalPaginas === 0 || pagina + 1 >= totalPaginas) {
      break;
    }
    pagina += 1;
  }

  return coletados;
}

/** @returns {Promise<object[]>} catálogo de produtos ativos (array simples). */
export function listarProdutosAtivos() {
  return apiGet('/produtos');
}

/** @param {number|string} id @returns {Promise<object>} agricultor completo, incluindo produtos vinculados. */
export function buscarAgricultor(id) {
  return apiGet('/agricultores/' + id);
}

/** @param {object} dados */
export function criarAgricultor(dados) {
  return apiPost('/agricultores', dados);
}

/** @param {number|string} id @param {object} dados */
export function atualizarAgricultor(id, dados) {
  return apiPut('/agricultores/' + id, dados);
}

/** @param {number|string} id */
export function excluirAgricultor(id) {
  return apiDelete('/agricultores/' + id);
}
