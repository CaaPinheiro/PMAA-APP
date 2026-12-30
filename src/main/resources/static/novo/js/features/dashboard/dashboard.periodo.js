import { el, limpar } from '../../shared/utils/dom.js';
import { anosDisponiveis, opcoesDeMes } from '../../shared/utils/dates.js';
import { icone } from '../../layout/icons.js';

/**
 * Seletor de período mensal.
 * @param {{
 *   aoAplicar?: (periodo: { mes: number, ano: number }) => void,
 *   idPrefixo?: string,
 *   rotulo?: string,
 *   opcoesAno?: Array<{ valor: string, rotulo: string }>
 * }} [opcoes]
 */
export function criarPeriodo({
  aoAplicar,
  idPrefixo = 'dashboard-periodo',
  rotulo = 'Período dos indicadores',
  opcoesAno = anosDisponiveis()
} = {}) {
  const anosExtras = new Set();
  let opcoesAnoAtuais = opcoesAno;
  const idMes = `${idPrefixo}-mes`;
  const idAno = `${idPrefixo}-ano`;

  const selectMes = el(
    'select',
    { id: idMes, class: 'field__control', required: true },
    opcoesDeMes().map((opcao) => el('option', { value: opcao.valor, text: opcao.rotulo }))
  );
  selectMes.insertBefore(el('option', { value: '', text: 'Mês' }), selectMes.firstChild);
  selectMes.value = '';

  const selectAno = el('select', { id: idAno, class: 'field__control', required: true });
  reconstruirAnos(selectAno, anosExtras, opcoesAnoAtuais);

  const erro = el('p', {
    class: 'dashboard-periodo__erro',
    role: 'alert',
    hidden: true
  });

  const formulario = el('form', {
    class: 'dashboard-periodo',
    novalidate: true,
    role: 'group',
    'aria-label': rotulo
  }, [
    criarCampoPeriodo(idMes, 'Mês', selectMes),
    criarCampoPeriodo(idAno, 'Ano', selectAno),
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
    reconstruirAnos(selectAno, anosExtras, opcoesAnoAtuais);
    selectAno.value = anoTexto;

    limparErros();
  }

  function definirOpcoesAno(novasOpcoes) {
    opcoesAnoAtuais = Array.isArray(novasOpcoes) ? novasOpcoes : [];
    reconstruirAnos(selectAno, anosExtras, opcoesAnoAtuais);
  }

  return { elemento: formulario, definirPeriodo, definirErro, definirOpcoesAno };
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

function reconstruirAnos(select, anosExtras, opcoesAno) {
  const valorAtual = select.value;
  limpar(select);
  select.appendChild(el('option', { value: '', text: 'Ano' }));

  const valores = new Set(opcoesAno.map((opcao) => opcao.valor));
  anosExtras.forEach((ano) => valores.add(ano));

  [...valores]
    .sort((a, b) => Number(b) - Number(a))
    .forEach((ano) => select.appendChild(el('option', { value: ano, text: ano })));

  if (valorAtual && valores.has(valorAtual)) {
    select.value = valorAtual;
  }
}
