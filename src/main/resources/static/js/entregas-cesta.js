// RF04 - Entrega de cestas às entidades + comprovante
let ENTREGAS_CESTA = [];
let paginaEntregasCesta = 0;
let tamanhoPaginaEntregasCesta = 10;
let totalPaginasEntregasCesta = 0;
let totalEntregasCesta = 0;

registrarPagina('entregas-cesta', async function () {
    conteudo(`
        <div class="page-header">
            <div><h2>🧺 Entrega de cestas</h2>
            <div class="sub">Distribuição dos alimentos às entidades beneficiárias</div></div>
            <button class="btn-primary" onclick="abrirFormEntregaCesta()">+ Registrar entrega</button>
        </div>
        <div class="filtros">
            <div class="campo"><label>Filtrar por entidade</label>
                <select id="filtro-beneficiario" onchange="filtrarEntregasCesta()">
                    <option value="">Todas as entidades</option>
                </select></div>
        </div>
        <div class="card"><div class="tabela-wrap">
            <table class="tabela">
                <thead><tr>
                    <th>Data</th><th>Entidade</th><th class="num">Cestas</th><th>Itens</th>
                    <th class="num">Quantidade</th><th>Registrado por</th><th></th>
                </tr></thead>
                <tbody id="tb-entregas-cesta"><tr><td colspan="7" class="vazio">Carregando...</td></tr></tbody>
            </table>
            <div class="paginacao-entregas-cesta">
                <span id="resumo-entregas-cesta"></span>
                <label>Por página
                    <select id="tamanho-entregas-cesta" onchange="alterarTamanhoEntregasCesta()">
                        <option value="10">10</option>
                        <option value="20">20</option>
                        <option value="50">50</option>
                        <option value="100">100</option>
                    </select>
                </label>
                <button type="button" class="btn-secundario" id="anterior-entregas-cesta"
                    onclick="mudarPaginaEntregasCesta(-1)">Anterior</button>
                <span id="pagina-entregas-cesta"></span>
                <button type="button" class="btn-secundario" id="proxima-entregas-cesta"
                    onclick="mudarPaginaEntregasCesta(1)">Próxima</button>
            </div>
        </div></div>`);

    const [beneficiarios, produtos] = await Promise.all([
        apiGet('/api/beneficiarios'), apiGet('/api/produtos')
    ]);
    BENEFICIARIOS = beneficiarios;
    PRODUTOS = produtos;

    document.getElementById('filtro-beneficiario').innerHTML =
        '<option value="">Todas as entidades</option>' +
        BENEFICIARIOS.map(b => `<option value="${b.id}">${escapar(b.nome)}</option>`).join('');

    await carregarEntregasCesta();
});

async function carregarEntregasCesta() {
    const filtro = document.getElementById('filtro-beneficiario').value;
    const tb = document.getElementById('tb-entregas-cesta');
    const parametros = new URLSearchParams({
        page: String(paginaEntregasCesta),
        size: String(tamanhoPaginaEntregasCesta)
    });
    if (filtro) parametros.set('beneficiarioId', filtro);

    try {
        const resultado = await apiGet('/api/entregas-cesta?' + parametros.toString());
        if (!resultado || !Array.isArray(resultado.content)) {
            throw new Error('A resposta paginada das entregas é inválida.');
        }
        if (resultado.totalPages > 0 && paginaEntregasCesta >= resultado.totalPages) {
            paginaEntregasCesta = resultado.totalPages - 1;
            return carregarEntregasCesta();
        }
        ENTREGAS_CESTA = resultado.content;
        paginaEntregasCesta = resultado.totalPages === 0 ? 0 : resultado.page;
        tamanhoPaginaEntregasCesta = resultado.size;
        totalPaginasEntregasCesta = resultado.totalPages;
        totalEntregasCesta = resultado.totalElements;
        renderizarPaginacaoEntregasCesta();
    } catch (erro) {
        tb.innerHTML = `<tr><td colspan="7" class="vazio">${escapar(erro.message || 'Não foi possível carregar as entregas.')}</td></tr>`;
        return;
    }

    if (!ENTREGAS_CESTA.length) {
        tb.innerHTML = '<tr><td colspan="7" class="vazio">Nenhuma entrega registrada.</td></tr>';
        return;
    }
    tb.innerHTML = ENTREGAS_CESTA.map(e => {
        return `
        <tr>
            <td>${fmtData(e.dataEntrega)}</td>
            <td><strong>${escapar(e.beneficiario.nome)}</strong></td>
            <td class="num">${e.quantidadeCestas}</td>
            <td>${e.quantidadeItens}</td>
            <td class="num">${fmtKg(e.totalKg)}</td>
            <td>${escapar(e.registradoPor ? e.registradoPor.nome : '') || '—'}</td>
            <td class="acoes">
                <button class="btn-icone" title="Comprovante" onclick="comprovanteEntregaCesta(${e.id})">🖨️</button>
                <button class="btn-icone" title="Excluir" onclick="excluirEntregaCesta(${e.id})">🗑️</button>
            </td>
        </tr>`;
    }).join('');
}

function filtrarEntregasCesta() {
    paginaEntregasCesta = 0;
    carregarEntregasCesta();
}

function mudarPaginaEntregasCesta(delta) {
    paginaEntregasCesta = Math.max(
        0,
        Math.min(paginaEntregasCesta + delta, Math.max(totalPaginasEntregasCesta - 1, 0))
    );
    carregarEntregasCesta();
}

function alterarTamanhoEntregasCesta() {
    tamanhoPaginaEntregasCesta = Number(document.getElementById('tamanho-entregas-cesta').value);
    paginaEntregasCesta = 0;
    carregarEntregasCesta();
}

function renderizarPaginacaoEntregasCesta() {
    const inicio = totalEntregasCesta === 0 ? 0 : paginaEntregasCesta * tamanhoPaginaEntregasCesta + 1;
    const fim = Math.min(totalEntregasCesta, (paginaEntregasCesta + 1) * tamanhoPaginaEntregasCesta);
    document.getElementById('resumo-entregas-cesta').textContent =
        `Exibindo ${inicio}–${fim} de ${totalEntregasCesta} registros`;
    document.getElementById('pagina-entregas-cesta').textContent =
        totalPaginasEntregasCesta ? `Página ${paginaEntregasCesta + 1} de ${totalPaginasEntregasCesta}` : 'Página 0 de 0';
    document.getElementById('tamanho-entregas-cesta').value = String(tamanhoPaginaEntregasCesta);
    document.getElementById('anterior-entregas-cesta').disabled = paginaEntregasCesta === 0;
    document.getElementById('proxima-entregas-cesta').disabled =
        totalPaginasEntregasCesta === 0 || paginaEntregasCesta >= totalPaginasEntregasCesta - 1;
}

function abrirFormEntregaCesta() {
    if (!BENEFICIARIOS.length) { toast('Cadastre uma entidade beneficiária antes.', 'erro'); return; }
    if (!PRODUTOS.length) { toast('Cadastre produtos antes.', 'erro'); return; }

    abrirModal('Registrar entrega de cestas', `
        <div class="linha-3">
            <div class="campo"><label>Entidade beneficiária *</label>
                <select id="f-beneficiario" required>
                    <option value="">Selecione...</option>
                    ${BENEFICIARIOS.map(b => `<option value="${b.id}">${escapar(b.nome)}</option>`).join('')}
                </select></div>
            <div class="campo"><label>Data da entrega *</label>
                <input type="date" id="f-data" value="${hojeISO()}" max="${hojeISO()}" required></div>
            <div class="campo"><label>Nº de cestas</label>
                <input type="number" id="f-cestas" value="1" min="1" step="1"></div>
        </div>
        <div class="campo">
            <label>Itens da cesta *</label>
            <div id="itens-container">${linhaItemHtml()}</div>
            <button type="button" class="btn-secundario btn-pequeno" style="margin-top:6px"
                onclick="adicionarLinhaItem()">+ Adicionar item</button>
            <div class="ajuda">O comprovante da entidade não exibe valores financeiros.</div>
        </div>
    `, async () => {
        const dados = {
            beneficiario: { id: parseInt(document.getElementById('f-beneficiario').value, 10) },
            dataEntrega: document.getElementById('f-data').value,
            quantidadeCestas: parseInt(document.getElementById('f-cestas').value, 10) || 1,
            itens: coletarItens()
        };
        const criada = await apiPost('/api/entregas-cesta', dados);
        fecharModal();
        toast('Entrega registrada.', 'sucesso');
        paginaEntregasCesta = 0;
        await carregarEntregasCesta();
        setTimeout(() => comprovanteEntregaCesta(criada.id), 250);
    }, { largo: true });
}

async function excluirEntregaCesta(id) {
    if (!confirm('Excluir esta entrega de cestas?')) return;
    try {
        await apiDelete('/api/entregas-cesta/' + id);
        toast('Entrega excluída.', 'sucesso');
        if (ENTREGAS_CESTA.length <= 1 && paginaEntregasCesta > 0) paginaEntregasCesta -= 1;
        await carregarEntregasCesta();
    } catch (e) { toast(e.message, 'erro'); }
}

// ===== RF04: comprovante de entrega de cesta (sem valores) =====
async function comprovanteEntregaCesta(id) {
    let e;
    try {
        e = await apiGet('/api/entregas-cesta/' + id);
    } catch (erro) {
        toast(erro.message || 'Não foi possível carregar o comprovante.', 'erro');
        return;
    }

    const linhas = e.itens.map(i => `
        <tr>
            <td>${escapar(i.produto ? i.produto.nome : 'Produto removido')}</td>
            <td class="num">${fmtNum(i.quantidadeKg)}</td>
        </tr>`).join('');
    const totalKg = e.itens.reduce((s, i) => s + i.quantidadeKg, 0);

    abrirDocumento('Comprovante de entrega de cestas', `
        <div class="documento">
            <h2>COMPROVANTE DE ENTREGA DE CESTAS</h2>
            <div class="org">Integra PMAA – Programa Municipal de Aquisição de Alimentos<br>${ORGAO}</div>
            <div class="info">
                <strong>Comprovante nº:</strong> ${String(e.id).padStart(6, '0')}<br>
                <strong>Entidade:</strong> ${escapar(e.beneficiario.nome)}<br>
                <strong>Responsável:</strong> ${escapar(e.beneficiario.responsavel)}<br>
                <strong>Data da entrega:</strong> ${fmtData(e.dataEntrega)}<br>
                <strong>Quantidade de cestas:</strong> ${e.quantidadeCestas}<br>
                <strong>Entregue por:</strong> ${escapar(e.registradoPor ? e.registradoPor.nome : '—')}
            </div>
            <table>
                <thead><tr><th>Produto</th><th class="num">Quantidade (kg)</th></tr></thead>
                <tbody>${linhas}</tbody>
                <tfoot><tr><td>Total</td><td class="num">${fmtNum(totalKg)}</td></tr></tfoot>
            </table>
            <div class="assinatura"><div class="linha">Assinatura do responsável pela entidade</div></div>
            ${rodapeDocumento()}
        </div>
    `, 'doc-comprovante-cesta');
}
