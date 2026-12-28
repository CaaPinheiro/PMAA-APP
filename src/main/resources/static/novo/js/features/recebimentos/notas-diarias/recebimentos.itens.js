import { el, limpar } from '../../../shared/utils/dom.js';
import { icone } from '../../../layout/icons.js';
import { formatarBRL } from '../../../shared/utils/money.js';
import { paraNumero } from '../../../shared/utils/formatters.js';
import { criarListState } from '../../../shared/components/list-state.js';
import {
  calcularSubtotalCentavos,
  calcularTotalCentavos,
  calcularTotalQuantidadeKg,
  formatarCentavosBRL,
  formatarTotalQuantidadeKg
} from './recebimentos.calculos.js';

export function criarEditorItens({ produtos = [] } = {}) {
  let proximoUid = 1;
  const linhas = [];

  const corpo = el('tbody');
  const cabecalho = el('thead', {}, [
    el('tr', {}, [
      el('th', { scope: 'col', text: 'Produto' }),
      el('th', { scope: 'col', class: 'is-numeric', text: 'Quantidade (kg)' }),
      el('th', { scope: 'col', class: 'is-numeric', text: 'Valor unitário' }),
      el('th', { scope: 'col', class: 'is-numeric', text: 'Subtotal' }),
      el('th', { scope: 'col', class: 'is-actions' }, [
        el('span', { class: 'sr-only', text: 'Ações' })
      ])
    ])
  ]);
  const rodape = el('tfoot');
  const tabela = el('table', { class: 'table recebimentos-itens__tabela' }, [
    cabecalho,
    corpo,
    rodape
  ]);

  const aviso = el('p', {
    class: 'recebimentos-itens__aviso',
    role: 'alert',
    hidden: true
  });

  const botaoAdicionar = el('button', {
    type: 'button',
    class: 'btn btn--secondary btn--sm',
    text: '+ Adicionar produto',
    onClick: adicionarLinha
  });

  const elemento = el('div', { class: 'recebimentos-itens' }, [
    el('div', { class: 'table-wrapper' }, [tabela]),
    aviso,
    el('div', { class: 'recebimentos-itens__acoes' }, [botaoAdicionar])
  ]);

  function produtoPorId(id) {
    const numero = Number(id);
    return produtos.find((produto) => Number(produto.id) === numero) || null;
  }

  function produtosUsados(excetoUid = null) {
    const usados = new Set();
    linhas.forEach((linha) => {
      if (linha.uid !== excetoUid && linha.produtoId !== null) {
        usados.add(Number(linha.produtoId));
      }
    });
    return usados;
  }

  function produtosDisponiveis() {
    const usados = produtosUsados();
    return produtos.filter((produto) => !usados.has(Number(produto.id)));
  }

  function mostrarAviso(mensagem) {
    aviso.textContent = mensagem;
    aviso.hidden = false;
  }

  function limparAviso() {
    aviso.textContent = '';
    aviso.hidden = true;
  }

  function adicionarLinha() {
    linhas.push({ uid: proximoUid++, produtoId: null, quantidade: '' });
    limparAviso();
    renderizar();
    const ultima = linhas[linhas.length - 1];
    if (ultima && ultima.refs && ultima.refs.select) ultima.refs.select.focus();
  }

  function removerLinha(uid) {
    const indice = linhas.findIndex((linha) => linha.uid === uid);
    if (indice < 0) return;
    linhas.splice(indice, 1);
    limparAviso();
    renderizar();
  }

  function aoTrocarProduto(linha, select) {
    const novoId = select.value ? Number(select.value) : null;

    if (novoId !== null && produtosUsados(linha.uid).has(novoId)) {
      select.value = linha.produtoId !== null ? String(linha.produtoId) : '';
      mostrarAviso('Este produto já foi adicionado nesta nota.');
      return;
    }

    linha.produtoId = novoId;
    linha.quantidade = linha.refs.quantidade.value;
    limparAviso();
    renderizar();
    const atual = linha.refs && linha.refs.select;
    if (atual) atual.focus();
  }

  function aoMudarQuantidade(linha, input) {
    linha.quantidade = input.value;
    atualizarLinha(linha);
  }

  function atualizarLinha(linha) {
    if (!linha.refs) return;

    const produto = produtoPorId(linha.produtoId);
    const subtotalCentavos = produto
      ? calcularSubtotalCentavos(linha.quantidade, produto.precoKg)
      : null;

    linha.refs.preco.textContent = formatarBRL(produto ? produto.precoKg : null);
    linha.refs.subtotal.textContent = formatarCentavosBRL(subtotalCentavos);
    atualizarTotais();
  }

  function totais() {
    const itens = linhas.flatMap((linha) => {
      const produto = produtoPorId(linha.produtoId);
      if (!produto || paraNumero(linha.quantidade) === null) return [];
      return [{
        quantidadeKg: linha.quantidade,
        precoPraticado: produto.precoKg
      }];
    });
    return {
      kg: calcularTotalQuantidadeKg(itens.map((item) => item.quantidadeKg)),
      kgFormatado: formatarTotalQuantidadeKg(itens.map((item) => item.quantidadeKg)),
      valorCentavos: calcularTotalCentavos(itens)
    };
  }

  function atualizarTotais() {
    limpar(rodape);
    const total = totais();

    rodape.appendChild(
      el('tr', { class: 'itens-nota__total' }, [
        el('th', { scope: 'row', text: 'Total' }),
        el('td', { class: 'is-numeric', text: total.kgFormatado }),
        el('td', {}),
        el('td', { class: 'is-numeric', text: formatarCentavosBRL(total.valorCentavos) }),
        el('td', {})
      ])
    );
  }

  function criarSelect(linha) {
    const usados = produtosUsados(linha.uid);
    const select = el('select', {
      class: 'field__control recebimentos-itens__produto',
      'aria-label': 'Produto do item'
    });

    select.appendChild(el('option', { value: '', text: 'Selecione o produto...' }));
    produtos
      .filter((produto) => !usados.has(Number(produto.id)))
      .forEach((produto) => {
        select.appendChild(el('option', { value: String(produto.id), text: produto.nome }));
      });

    select.value = linha.produtoId !== null ? String(linha.produtoId) : '';
    select.addEventListener('change', () => aoTrocarProduto(linha, select));
    return select;
  }

  function renderizar() {
    limpar(corpo);

    if (linhas.length === 0) {
      corpo.appendChild(
        el('tr', {}, [
          el('td', { colspan: '5', class: 'data-table__vazio' }, [
            criarListState({ estado: 'vazio', mensagem: 'Nenhum produto adicionado.' })
          ])
        ])
      );
      botaoAdicionar.disabled = produtos.length === 0;
      botaoAdicionar.title = produtos.length === 0 ? 'Cadastre produtos ativos antes de receber.' : '';
      atualizarTotais();
      return;
    }

    linhas.forEach((linha, indice) => {
      const produto = produtoPorId(linha.produtoId);
      const select = criarSelect(linha);
      const quantidade = el('input', {
        type: 'text',
        inputmode: 'decimal',
        autocomplete: 'off',
        class: 'field__control recebimentos-itens__quantidade',
        placeholder: '0,00',
        'aria-label': `Quantidade em kg do item ${indice + 1}`,
        value: linha.quantidade ?? ''
      });
      const preco = el('td', { class: 'is-numeric', text: formatarBRL(produto ? produto.precoKg : null) });
      const subtotal = el('td', { class: 'is-numeric', text: '' });

      quantidade.addEventListener('input', () => aoMudarQuantidade(linha, quantidade));

      const remover = el('button', {
        type: 'button',
        class: 'icon-btn',
        'aria-label': produto ? `Remover ${produto.nome}` : 'Remover item',
        html: icone('excluir'),
        onClick: () => removerLinha(linha.uid)
      });

      linha.refs = { select, quantidade, preco, subtotal };
      linha.quantidade = quantidade.value;

      corpo.appendChild(
        el('tr', {}, [
          el('td', {}, [select]),
          el('td', { class: 'is-numeric' }, [quantidade]),
          preco,
          subtotal,
          el('td', { class: 'is-actions data-table__acoes' }, [remover])
        ])
      );
    });

    const disponiveis = produtosDisponiveis().length;
    botaoAdicionar.disabled = disponiveis === 0;
    botaoAdicionar.title = disponiveis === 0
      ? 'Todos os produtos ativos já foram adicionados.'
      : '';

    linhas.forEach(atualizarLinha);
  }

  /**
   * Itens preenchidos prontos para o payload. Deve ser chamado após `validar()`.
   * @returns {Array<{ produtoId: number, quantidadeKg: number }>}
   */
  function obterItens() {
    return linhas.map((linha) => ({
      produtoId: Number(linha.produtoId),
      quantidadeKg: paraNumero(linha.quantidade)
    }));
  }

  /**
   * @returns {string|null} mensagem de erro ou `null` quando válido.
   */
  function validar() {
    if (linhas.length === 0) return 'Adicione pelo menos um produto.';
    if (linhas.some((linha) => linha.produtoId === null)) return 'Selecione o produto de cada item.';

    const ids = linhas.map((linha) => Number(linha.produtoId));
    if (new Set(ids).size !== ids.length) return 'Este produto já foi adicionado nesta nota.';

    for (const linha of linhas) {
      const quantidade = paraNumero(linha.quantidade);
      if (quantidade === null || quantidade <= 0) {
        return 'Informe uma quantidade maior que zero para todos os produtos.';
      }
    }

    return null;
  }

  renderizar();

  return { elemento, obterItens, validar };
}
