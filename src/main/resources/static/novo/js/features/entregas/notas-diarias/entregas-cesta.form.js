import { el, substituirConteudo } from '../../../shared/utils/dom.js';
import { abrirModal } from '../../../shared/components/modal.js';
import { criarFormSection } from '../../../shared/components/form-section.js';
import { formatarQuantidade } from '../../../shared/utils/formatters.js';
import { paraISO } from '../../../shared/utils/dates.js';
import { criarEntregaCesta } from './entregas-cesta.service.js';

/**
 * @param {{ beneficiarios: object[], produtos: object[], aoSalvo?: (entrega: object) => unknown, aoFechar?: () => void }} opcoes
 */
export function abrirFormularioEntregaCesta({
  beneficiarios = [],
  produtos = [],
  aoSalvo = null,
  aoFechar = null
} = {}) {
  const hoje = paraISO(new Date());
  const beneficiario = el('select', {
    class: 'field__control',
    required: true,
    'aria-label': 'Beneficiário'
  }, [
    el('option', { value: '', text: 'Selecione o beneficiário...' }),
    ...beneficiarios.map((item) => el('option', {
      value: String(item.id),
      text: item.nome
    }))
  ]);
  const data = el('input', {
    type: 'date',
    class: 'field__control',
    value: hoje,
    max: hoje,
    required: true,
    'aria-label': 'Data da entrega'
  });
  const quantidadeCestas = el('input', {
    type: 'number',
    class: 'field__control',
    value: '1',
    min: '1',
    max: '2147483647',
    step: '1',
    required: true,
    inputMode: 'numeric',
    'aria-label': 'Quantidade de cestas'
  });
  const editor = criarEditorItens(produtos);

  const conteudo = el('div', { class: 'entregas-cesta-form' }, [
    criarFormSection({
      titulo: 'Dados da entrega',
      icone: 'entregas',
      conteudo: [
        el('div', { class: 'entregas-cesta-form__grade' }, [
          campo('Beneficiário *', beneficiario),
          campo('Data da entrega *', data),
          campo('Quantidade de cestas *', quantidadeCestas)
        ])
      ]
    }),
    criarFormSection({
      titulo: 'Produtos entregues',
      icone: 'produtos',
      descricao: 'Informe cada produto e sua quantidade em kg. A quantidade de cestas é independente dos produtos.',
      conteudo: [editor.elemento]
    })
  ]);

  const modal = abrirModal({
    titulo: 'Registrar entrega de cestas',
    descricao: 'Distribuição dos produtos à entidade beneficiária.',
    largura: 'larga',
    conteudo,
    aoFechar,
    acoes: [
      {
        rotulo: 'Cancelar',
        variante: 'secundaria',
        aoAcionar: (contexto) => contexto.fechar()
      },
      {
        rotulo: 'Registrar entrega',
        variante: 'primaria',
        fecharAoAcionar: false,
        aoAcionar: async (contexto) => {
          contexto.limparErro();
          const erro = validar();
          if (erro) {
            contexto.mostrarErro(erro);
            return;
          }

          contexto.definirProcessando(true, 'Salvando...');
          try {
            const criada = await criarEntregaCesta({
              beneficiario: { id: Number(beneficiario.value) },
              dataEntrega: data.value,
              quantidadeCestas: Number(quantidadeCestas.value),
              itens: editor.obterItens()
            });
            contexto.fechar();
            if (aoSalvo) await aoSalvo(criada);
          } catch (falha) {
            contexto.definirProcessando(false);
            contexto.mostrarErro(
              falha && falha.message ? falha.message : 'Não foi possível registrar a entrega.'
            );
          }
        }
      }
    ]
  });

  function validar() {
    if (!beneficiario.value) return 'Selecione o beneficiário.';
    const dataHoje = paraISO(new Date());
    data.max = dataHoje;
    const erroData = validarDataEntrega(data.value, dataHoje);
    if (erroData) return erroData;
    if (!data.validity.valid) return 'Informe uma data válida, até hoje.';
    if (!quantidadeCestasValida(quantidadeCestas.value) ||
        !quantidadeCestas.validity.valid) {
      return 'Informe uma quantidade inteira de cestas entre 1 e 2.147.483.647.';
    }
    return editor.validar();
  }

  return modal;
}

function campo(rotulo, controle) {
  const id = 'entrega-cesta-' + Math.random().toString(36).slice(2, 9);
  controle.id = id;
  return el('div', { class: 'field' }, [
    el('label', { class: 'field__label', for: id, text: rotulo }),
    controle
  ]);
}

function criarEditorItens(produtos) {
  let proximoId = 1;
  const linhas = [{ id: proximoId++, produtoId: '', quantidade: '' }];
  const corpo = el('tbody');
  const rodape = el('tfoot');
  const aviso = el('p', { class: 'entregas-cesta-form__aviso', role: 'alert', hidden: true });

  const tabela = el('table', { class: 'table entregas-cesta-form__tabela' }, [
    el('thead', {}, el('tr', {}, [
      el('th', { scope: 'col', text: 'Produto' }),
      el('th', { scope: 'col', class: 'is-numeric', text: 'Quantidade (kg)' }),
      el('th', { scope: 'col', class: 'is-actions' }, [
        el('span', { class: 'sr-only', text: 'Ações' })
      ])
    ])),
    corpo,
    rodape
  ]);
  const botaoAdicionar = el('button', {
    type: 'button',
    class: 'btn btn--secondary btn--sm',
    text: '+ Adicionar produto',
    onClick: () => {
      linhas.push({ id: proximoId++, produtoId: '', quantidade: '' });
      aviso.hidden = true;
      renderizar();
    }
  });
  const elemento = el('div', { class: 'entregas-cesta-form__itens' }, [
    el('div', { class: 'table-wrapper' }, [tabela]),
    aviso,
    el('div', { class: 'entregas-cesta-form__acoes' }, [botaoAdicionar])
  ]);

  function renderizar() {
    substituirConteudo(corpo, null);
    linhas.forEach((linha, indice) => {
      const select = el('select', {
        class: 'field__control entregas-cesta-form__produto',
        required: true,
        'aria-label': `Produto do item ${indice + 1}`
      }, [
        el('option', { value: '', text: 'Selecione o produto...' }),
        ...produtos.map((produto) => el('option', {
          value: String(produto.id),
          text: produto.nome
        }))
      ]);
      select.value = linha.produtoId;
      select.addEventListener('change', () => {
        linha.produtoId = select.value;
      });

      const quantidade = el('input', {
        type: 'number',
        class: 'field__control entregas-cesta-form__quantidade',
        min: '0.001',
        max: '999999999.999',
        step: '0.001',
        required: true,
        inputMode: 'decimal',
        placeholder: '0,000',
        value: linha.quantidade,
        'aria-label': `Quantidade em kg do item ${indice + 1}`
      });
      quantidade.addEventListener('input', () => {
        linha.quantidade = quantidade.value;
        atualizarTotal();
      });

      const remover = el('button', {
        type: 'button',
        class: 'icon-btn',
        'aria-label': `Remover item ${indice + 1}`,
        text: '×',
        disabled: linhas.length === 1,
        onClick: () => {
          if (linhas.length === 1) return;
          const posicao = linhas.findIndex((item) => item.id === linha.id);
          if (posicao >= 0) linhas.splice(posicao, 1);
          renderizar();
        }
      });
      corpo.appendChild(el('tr', {}, [
        el('td', {}, [select]),
        el('td', { class: 'is-numeric' }, [quantidade]),
        el('td', { class: 'is-actions' }, [remover])
      ]));
    });

    botaoAdicionar.disabled = produtos.length === 0;
    botaoAdicionar.title = produtos.length === 0 ? 'Cadastre produtos ativos antes de registrar.' : '';
    atualizarTotal();
  }

  function atualizarTotal() {
    const total = linhas.reduce((soma, linha) => {
      const valor = Number(String(linha.quantidade).replace(',', '.'));
      return Number.isFinite(valor) && valor > 0 ? soma + valor : soma;
    }, 0);
    substituirConteudo(rodape, el('tr', { class: 'itens-nota__total' }, [
      el('th', { scope: 'row', text: 'Total' }),
      el('td', { class: 'is-numeric', text: formatarQuantidade(total, { unidade: 'kg' }) }),
      el('td', {})
    ]));
  }

  function obterItens() {
    return linhas.map((linha) => ({
      produto: { id: Number(linha.produtoId) },
      quantidadeKg: Number(String(linha.quantidade).replace(',', '.'))
    }));
  }

  function validar() {
    if (produtos.length === 0) return 'Cadastre pelo menos um produto ativo antes de registrar a entrega.';
    if (linhas.length === 0) return 'Adicione pelo menos um produto.';
    for (const [indice, linha] of linhas.entries()) {
      if (!linha.produtoId) return `Selecione o produto do item ${indice + 1}.`;
      const campoQuantidade = corpo.querySelectorAll('input')[indice];
      if (!quantidadeKgValida(linha.quantidade) ||
          !campoQuantidade || !campoQuantidade.validity.valid) {
        return `Informe para o item ${indice + 1} uma quantidade entre 0,001 e 999.999.999,999 kg, com até três casas decimais.`;
      }
    }
    return null;
  }

  renderizar();
  return { elemento, obterItens, validar };
}

export function quantidadeCestasValida(valor) {
  const texto = String(valor || '');
  if (!/^\d+$/.test(texto)) return false;
  const quantidade = texto.replace(/^0+(?=\d)/, '');
  return quantidade !== '0' &&
    (quantidade.length < 10 ||
      (quantidade.length === 10 && quantidade <= '2147483647'));
}

export function validarDataEntrega(valor, hoje) {
  if (!valor) return 'Informe a data da entrega.';
  if (valor > hoje) return 'Informe uma data válida, até hoje.';
  return null;
}

function quantidadeKgValida(valor) {
  const texto = String(valor || '');
  const correspondencia = texto.match(/^(\d+)(?:[.,](\d{1,3}))?$/);
  if (!correspondencia) return false;

  const parteInteira = correspondencia[1].replace(/^0+(?=\d)/, '');
  const parteDecimal = correspondencia[2] || '';
  const dentroDoLimite = parteInteira.length < 9 ||
    (parteInteira.length === 9 && parteInteira <= '999999999');
  const maiorQueZero = parteInteira !== '0' || /[1-9]/.test(parteDecimal);
  return maiorQueZero && dentroDoLimite;
}
