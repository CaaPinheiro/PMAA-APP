// Cliente HTTP central: anexa o token JWT e trata os erros da API.
async function req(metodo, url, corpo, config) {
    const opcoes = { method: metodo, headers: { 'Content-Type': 'application/json' } };
    if (config && config.signal) opcoes.signal = config.signal;
    const token = localStorage.getItem('integrapmaa_token');
    if (token) opcoes.headers['Authorization'] = 'Bearer ' + token;
    if (corpo !== undefined) opcoes.body = JSON.stringify(corpo);

    let resposta;
    try {
        resposta = await fetch(url, opcoes);
    } catch (e) {
        if (e && e.name === 'AbortError') throw e;
        throw new Error('Nao foi possivel falar com o servidor. Ele ainda esta rodando?');
    }

    if (resposta.status === 401) {
        sair('Sua sessao expirou. Entre novamente.');
        throw new Error('Sessao expirada');
    }
    if (resposta.status === 403) {
        throw new Error('Acesso negado. Esta operação exige perfil de administrador.');
    }
    if (resposta.status === 204) return null;

    const dados = await resposta.json().catch(() => null);
    if (!resposta.ok) {
        throw new Error((dados && dados.mensagem) || ('Erro ' + resposta.status));
    }
    return dados;
}

const apiGet    = (url, config) => req('GET', url, undefined, config);
const apiPost   = (url, corpo) => req('POST', url, corpo);
const apiPut    = (url, corpo) => req('PUT', url, corpo);
const apiDelete = (url)        => req('DELETE', url);

/**
 * Percorre todas as páginas de um endpoint paginado e devolve a lista agregada.
 */
async function apiGetTodasPaginas(url, params) {
    params = params || {};
    const tamanho = params.size || 100;
    const coletados = [];
    let pagina = 0;
    while (true) {
        const query = new URLSearchParams(Object.assign({}, params, {
            page: String(pagina), size: String(tamanho)
        }));
        const resposta = await apiGet(url + '?' + query.toString());
        const conteudo = Array.isArray(resposta.content) ? resposta.content : [];
        coletados.push(...conteudo);
        const totalPages = resposta.totalPages || 0;
        if (conteudo.length === 0 || resposta.last || totalPages === 0 || pagina + 1 >= totalPages) {
            break;
        }
        pagina += 1;
    }
    return coletados;
}
