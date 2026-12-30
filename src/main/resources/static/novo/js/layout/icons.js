/**
 * Ícones do sistema: Google Material Symbols, variante Outlined.
 */
const ICONES = {
  dashboard: 'dashboard',
  recebimentos: 'inbox',
  entregas: 'shopping_basket',
  pagamentos: 'payments',
  saldo: 'money_bag',
  agricultores: 'person',
  produtos: 'eco',
  beneficiarios: 'account_balance',
  menu: 'menu',
  recolher: 'keyboard_double_arrow_left',
  expandir: 'keyboard_double_arrow_right',
  chevron: 'expand_more',
  sair: 'logout',
  fechar: 'close',
  buscar: 'search',
  add: 'add',
  filtrar: 'filter_alt',
  'mais-acoes': 'more_vert',
  aviso: 'warning',
  anterior: 'chevron_left',
  proxima: 'chevron_right',
  ordenar: 'unfold_more',
  'ordenar-asc': 'arrow_upward',
  'ordenar-desc': 'arrow_downward',
  editar: 'edit',
  excluir: 'delete',
  imprimir: 'print',
  chave: 'key',
  visualizar: 'visibility'
};

export function icone(nome) {
  const simbolo = ICONES[nome];
  return simbolo
    ? `<span class="material-symbols-outlined" aria-hidden="true">${simbolo}</span>`
    : '';
}
