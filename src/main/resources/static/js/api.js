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
        if (!config || config.sessao !== false) {
            finalizarSessaoExpirada('Sua sessao expirou. Entre novamente.');
        }
        const erro = new Error('Sessao expirada');
        erro.status = 401;
        throw erro;
    }
    if (resposta.status === 403) {
        const erro = new Error('Acesso negado. Esta operação exige perfil de administrador.');
        erro.status = 403;
        throw erro;
    }
    if (resposta.status === 204) return null;

    const dados = await resposta.json().catch(() => null);
    if (!resposta.ok) {
        const erro = new Error((dados && dados.mensagem) || ('Erro ' + resposta.status));
        erro.status = resposta.status;
        throw erro;
    }
    return dados;
}

const apiGet    = (url, config) => req('GET', url, undefined, config);
const apiPost   = (url, corpo, config) => req('POST', url, corpo, config);
const apiPut    = (url, corpo, config) => req('PUT', url, corpo, config);
const apiDelete = (url, config)        => req('DELETE', url, undefined, config);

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
