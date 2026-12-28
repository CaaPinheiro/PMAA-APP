import { el, limpar } from '../../shared/utils/dom.js';
import { anosDisponiveis, opcoesDeMes } from '../../shared/utils/dates.js';
import { icone } from '../../layout/icons.js';

const ID_MES = 'dashboard-periodo-mes';
const ID_ANO = 'dashboard-periodo-ano';

/**
 * Seletor de período do Dashboard.
 * @param {{ aoAplicar?: (periodo: { mes: number, ano: number }) => void }} [opcoes]
 */
export function criarPeriodo({ aoAplicar } = {}) {
  const anosExtras = new Set();

  const selectMes = el(
    'select',
    { id: ID_MES, class: 'field__control', required: true },
    opcoesDeMes().map((opcao) => el('option', { value: opcao.valor, text: opcao.rotulo }))
  );
  selectMes.insertBefore(el('option', { value: '', text: 'Mês' }), selectMes.firstChild);
  selectMes.value = '';

  const selectAno = el('select', { id: ID_ANO, class: 'field__control', required: true });
  reconstruirAnos(selectAno, anosExtras);

  const erro = el('p', {
    class: 'dashboard-periodo__erro',
    role: 'alert',
    hidden: true
  });

  const formulario = el('form', {
    class: 'dashboard-periodo',
    novalidate: true,
    role: 'group',
    'aria-label': 'Período dos indicadores'
  }, [
    criarCampoPeriodo(ID_MES, 'Mês', selectMes),
    criarCampoPeriodo(ID_ANO, 'Ano', selectAno),
    erro
  ]);

  selectMes.addEventListener('change', () => {
    limparErros();
    aplicar();
  });
  selectAno.addEventListener('change', () => {
    limparErros();
    aplicar();
  });

  formulario.addEventListener('submit', (evento) => {
    evento.preventDefault();

    const mes = selectMes.value;
    const ano = selectAno.value;

    if (!mes || !ano) {
      const campoInvalido = !mes ? selectMes : selectAno;
      campoInvalido.setAttribute('aria-invalid', 'true');
      campoInvalido.focus();
      definirErro('Selecione mês e ano para aplicar o período.');
      return;
    }

    aplicar();
  });

  function aplicar() {
    const mes = selectMes.value;
    const ano = selectAno.value;

    if (!mes || !ano) return;

    definirErro(null);
    if (typeof aoAplicar === 'function') {
      aoAplicar({ mes: Number(mes), ano: Number(ano) });
    }
  }

  function definirErro(mensagem) {
    erro.textContent = mensagem || '';
    erro.hidden = !mensagem;
  }

  function limparErros() {
    selectMes.removeAttribute('aria-invalid');
    selectAno.removeAttribute('aria-invalid');
    definirErro(null);
  }

  function definirPeriodo(mes, ano) {
    const mesTexto = String(mes);
    const anoTexto = String(ano);

    selectMes.value = opcoesDeMes().some((opcao) => opcao.valor === mesTexto)
      ? mesTexto
      : '';

    anosExtras.add(anoTexto);
    reconstruirAnos(selectAno, anosExtras);
    selectAno.value = anoTexto;

    limparErros();
  }

  return { elemento: formulario, definirPeriodo, definirErro };
}

function criarCampoPeriodo(id, rotulo, select) {
  return el('div', { class: 'field dashboard-periodo__campo' }, [
    el('label', { class: 'sr-only', for: id, text: rotulo }),
    el('div', { class: 'dashboard-periodo__select' }, [
      select,
      el('span', {
        class: 'icone icone--sm dashboard-periodo__seta',
        html: icone('chevron'),
        'aria-hidden': 'true'
      })
    ])
  ]);
}

function reconstruirAnos(select, anosExtras) {
  const valorAtual = select.value;
  limpar(select);
  select.appendChild(el('option', { value: '', text: 'Ano' }));

  const valores = new Set(anosDisponiveis().map((opcao) => opcao.valor));
  anosExtras.forEach((ano) => valores.add(ano));

  [...valores]
    .sort((a, b) => Number(b) - Number(a))
    .forEach((ano) => select.appendChild(el('option', { value: ano, text: ano })));

  if (valorAtual && valores.has(valorAtual)) {
    select.value = valorAtual;
  }
}
