import { el, substituirConteudo } from '../../shared/utils/dom.js';
import { criarPageHeader } from '../../layout/page-header.js';
import { criarFilterBar } from '../../shared/components/filter-bar.js';
import { criarDataTable } from '../../shared/components/data-table.js';
import { criarListState } from '../../shared/components/list-state.js';
import { criarIndicatorCard } from '../../shared/components/indicator-card.js';
import { confirmarAcao } from '../../shared/components/confirm-dialog.js';
import { mostrarToast } from '../../shared/components/toast.js';
import { abrirDetalhePagamento } from './pagamentos.detalhe.modal.js';
import { formatarBRL } from '../../shared/utils/money.js';
import { formatarDocumento, formatarQuantidade, textoOuTraco } from '../../shared/utils/formatters.js';
import { formatarData, mesAtual, anoAtual, nomeDoMes, opcoesDeMes } from '../../shared/utils/dates.js';
import {
  consultarSaldoAgricultor,
  consultarSaldosPeriodo,
  listarAgricultoresSaldo,
  autorizarSaldo
} from './saldos.service.js';

const ANO_MINIMO = 2000;
const ANO_MAXIMO = 2100;

export function renderizarSaldos() {
  let agricultores = [];
  let sequencia = 0;
  let controlador = null;
  let ultimaConsulta = null;
  let autorizando = false;

  const agoraMes = mesAtual();
  const agoraAno = anoAtual();
  const anos = Array.from(
    { length: ANO_MAXIMO - ANO_MINIMO + 1 },
    (_, indice) => ({
      valor: String(ANO_MINIMO + indice),
      rotulo: String(ANO_MINIMO + indice)
    })
  );

  const cabecalho = criarPageHeader({
    titulo: 'Saldo mensal',
    descricao: 'Consulta dos saldos calculados a partir dos recebimentos dos agricultores.'
  });

  const filtros = criarFilterBar({
    campos: [
      {
        nome: 'agricultorId',
        rotulo: 'Agricultor',
        tipo: 'select',
        opcoes: [],
        placeholder: 'Todos os agricultores'
      },
      {
        nome: 'mes',
        rotulo: 'Mês',
        tipo: 'select',
        opcoes: opcoesDeMes(),
        valor: agoraMes
      },
      {
        nome: 'ano',
        rotulo: 'Ano',
        tipo: 'select',
        opcoes: anos,
        valor: agoraAno
      }
    ],
    rotuloAplicar: 'Consultar saldo',
    aoLimpar: () => {
      const campoMes = filtros.elemento.querySelector('#filtro-mes');
      const campoAno = filtros.elemento.querySelector('#filtro-ano');
      if (campoMes) campoMes.value = mesAtual();
      if (campoAno) campoAno.value = anoAtual();
    },
    aoAplicar: consultar
  });

  const resultado = el('section', {
    class: 'saldos__resultado',
    'aria-live': 'polite',
    'aria-busy': 'false'
  });

  const raiz = el('div', { class: 'saldos' }, [
    cabecalho,
    el('section', { class: 'card saldos__controles', 'data-print-hidden': '' }, filtros.elemento),
    resultado
  ]);

  substituirConteudo(
    resultado,
    criarListState({
      estado: 'vazio',
      mensagem: 'Selecione o período e, se desejar, um agricultor.',
      detalhe: 'A consulta pode mostrar um saldo individual ou a visão geral do período.'
    })
  );

  carregarAgricultores();
  return raiz;

  async function carregarAgricultores() {
    try {
      agricultores = await listarAgricultoresSaldo();
      if (!Array.isArray(agricultores)) {
        throw new Error('A resposta da lista de agricultores é inválida.');
      }

      const campoAgricultor = filtros.elemento.querySelector('#filtro-agricultorId');
      if (!campoAgricultor) return;

      const placeholder = el('option', {
        value: '',
        text: 'Todos os agricultores'
      });
      campoAgricultor.replaceChildren(
        placeholder,
        ...agricultores.map((agricultor) => el('option', {
          value: String(agricultor.id),
          text: agricultor.nome
        }))
      );
    } catch (erro) {
      mostrarToast(
        erro && erro.message
          ? 'Não foi possível carregar os agricultores: ' + erro.message
          : 'Não foi possível carregar os agricultores.',
        { tipo: 'erro' }
      );
    }
  }

  async function consultar(valores, snapshotAutorizado = null) {
    const mes = Number(valores.mes);
    const ano = Number(valores.ano);
    if (!Number.isInteger(mes) || mes < 1 || mes > 12 ||
        !Number.isInteger(ano) || ano < ANO_MINIMO || ano > ANO_MAXIMO) {
      substituirConteudo(
        resultado,
        criarListState({
          estado: 'erro',
          mensagem: 'Período inválido.',
          detalhe: `Selecione um mês e um ano entre ${ANO_MINIMO} e ${ANO_MAXIMO}.`
        })
      );
      return;
    }

    if (controlador) controlador.abort();
    controlador = new AbortController();
    const atual = ++sequencia;
    ultimaConsulta = {
      agricultorId: valores.agricultorId || '',
      mes,
      ano
    };

    resultado.setAttribute('aria-busy', 'true');
    substituirConteudo(
      resultado,
      criarListState({
        estado: 'carregando',
        mensagem: 'Consultando saldo mensal...'
      })
    );

    atualizarFiltrosAtivos(ultimaConsulta);

    try {
      if (ultimaConsulta.agricultorId) {
        const saldo = await consultarSaldoAgricultor(
          ultimaConsulta.agricultorId,
          mes,
          ano,
          { signal: controlador.signal }
        );
        if (atual !== sequencia) return;

        validarSaldo(saldo);
        if (Number(saldo.mes) !== mes || Number(saldo.ano) !== ano) {
          throw new Error('O período retornado pelo servidor não corresponde ao período solicitado.');
        }
        renderizarIndividual(saldo, snapshotAutorizado);
      } else {
        const saldos = await consultarSaldosPeriodo(mes, ano, { signal: controlador.signal });
        if (atual !== sequencia) return;

        if (!Array.isArray(saldos)) {
          throw new Error('A resposta da consulta de saldos é inválida.');
        }
        renderizarPeriodo(mes, ano, saldos);
      }
    } catch (erro) {
      if (erro && erro.name === 'AbortError') return;
      if (atual !== sequencia) return;

      substituirConteudo(
        resultado,
        criarListState({
          estado: 'erro',
          mensagem: 'Não foi possível consultar o saldo mensal.',
          detalhe: erro && erro.message ? erro.message : null,
          aoTentarNovamente: () => {
            if (!ultimaConsulta) return;
            filtros.limpar();
            if (ultimaConsulta.agricultorId) {
              const campo = filtros.elemento.querySelector('#filtro-agricultorId');
              if (campo) campo.value = ultimaConsulta.agricultorId;
            }
            const campoMes = filtros.elemento.querySelector('#filtro-mes');
            const campoAno = filtros.elemento.querySelector('#filtro-ano');
            if (campoMes) campoMes.value = String(ultimaConsulta.mes);
            if (campoAno) campoAno.value = String(ultimaConsulta.ano);
            consultar(filtros.valores());
          }
        })
      );
    } finally {
      if (atual === sequencia) {
        controlador = null;
        resultado.setAttribute('aria-busy', 'false');
      }
    }
  }

  function atualizarFiltrosAtivos(valores) {
    const ativos = [
      {
        rotulo: nomeDoMes(valores.mes) + ' de ' + valores.ano,
        aoRemover: () => {
          const campoMes = filtros.elemento.querySelector('#filtro-mes');
          const campoAno = filtros.elemento.querySelector('#filtro-ano');
          if (campoMes) campoMes.value = mesAtual();
          if (campoAno) campoAno.value = anoAtual();
          consultar(filtros.valores());
        }
      }
    ];

    if (valores.agricultorId) {
      const agricultor = agricultores.find((item) => String(item.id) === String(valores.agricultorId));
      ativos.push({
        rotulo: agricultor ? agricultor.nome : 'Agricultor selecionado',
        aoRemover: () => {
          const campo = filtros.elemento.querySelector('#filtro-agricultorId');
          if (campo) campo.value = '';
          consultar(filtros.valores());
        }
      });
    }

    filtros.definirAtivos(ativos);
  }

  function renderizarIndividual(saldo, snapshotAutorizado = null) {
    if (!(Number(saldo.totalEntregas) > 0)) {
      substituirConteudo(
        resultado,
        criarListState({
          estado: 'vazio',
          mensagem: 'Nenhum recebimento no período.',
          detalhe: `${textoOuTraco(saldo.agricultorNome)} não possui entregas registradas em ${nomeDoMes(saldo.mes)} de ${saldo.ano}.`
        })
      );
      return;
    }

    const situacao = saldo.pago
      ? `Saldo autorizado${saldo.dataPagamento ? ' em ' + formatarData(saldo.dataPagamento) : ''}`
      : 'Saldo aguardando autorização';

    const identificacao = el('header', { class: 'saldos__identificacao' }, [
      el('p', { class: 'saldos__orgao', text: 'Integra PMAA · Programa Municipal de Aquisição de Alimentos' }),
      el('h2', { text: textoOuTraco(saldo.agricultorNome) }),
      el('p', {
        class: 'saldos__identificadores',
        text: `CPF ${formatarDocumento(saldo.cpf)} · DAP ${textoOuTraco(saldo.numeroDap)}`
      }),
      el('p', {
        class: 'saldos__referencia',
        text: `${nomeDoMes(saldo.mes)} de ${saldo.ano} · ${saldo.totalEntregas} entrega(s)`
      }),
      el('span', {
        class: `badge${saldo.pago ? ' badge--success' : ''}`,
        text: situacao
      })
    ]);

    const indicadores = el('section', { class: 'saldos__indicadores', 'aria-label': 'Resumo do saldo' }, [
      criarIndicatorCard({
        rotulo: 'Entregas',
        valor: saldo.totalEntregas,
        formato: 'numero'
      }),
      criarIndicatorCard({
        rotulo: 'Quantidade total',
        valor: saldo.quantidadeTotalKg,
        formato: 'quantidade',
        unidade: 'kg'
      }),
      criarIndicatorCard({
        rotulo: 'Valor total',
        valor: saldo.valorTotal,
        formato: 'moeda',
        destaque: true
      })
    ]);

    const itens = Array.isArray(saldo.itens) ? saldo.itens : [];
    const tabela = criarDataTable({
      colunas: [
        { chave: 'produto', rotulo: 'Produto' },
        {
          chave: 'quantidadeKg',
          rotulo: 'Quantidade',
          alinhamento: 'fim',
          formatar: (linha) => formatarQuantidade(linha.quantidadeKg, { unidade: 'kg' })
        },
        {
          chave: 'precoUnitario',
          rotulo: 'Preço unitário/kg',
          alinhamento: 'fim',
          formatar: (linha) => formatarBRL(linha.precoUnitario)
        },
        {
          chave: 'subtotal',
          rotulo: 'Subtotal',
          alinhamento: 'fim',
          formatar: (linha) => formatarBRL(linha.subtotal)
        }
      ],
      linhas: itens,
      vazio: 'Nenhum produto recebido neste período.',
      larguraMinima: 680,
      rotuloCarregando: 'Carregando produtos...'
    });

    const rodape = el('tfoot', {}, [
      el('tr', {}, [
        el('th', { scope: 'row', text: 'Total do período' }),
        el('td', { class: 'is-numeric', text: formatarQuantidade(saldo.quantidadeTotalKg, { unidade: 'kg' }) }),
        el('td', { class: 'is-numeric', text: '—' }),
        el('td', { class: 'is-numeric', text: formatarBRL(saldo.valorTotal) })
      ])
    ]);
    tabela.elemento.querySelector('table').appendChild(rodape);

    const secaoTabela = el('section', { class: 'card saldos__secao' }, [
      el('h2', { class: 'card__title', text: 'Produtos do período' }),
      tabela.elemento
    ]);

    const avisoSnapshot = el('p', {
      class: 'saldos__nota',
      text: 'Os valores desta consulta são calculados pelo backend a partir dos recebimentos atuais. Quando houver uma autorização, esta tela indica a situação, mas não confirma valores financeiros efetivamente pagos.'
    });

    const acoes = [];
    if (!saldo.pago) {
      acoes.push(el('button', {
        type: 'button',
        class: 'btn btn--primary',
        text: 'Autorizar saldo',
        onClick: () => autorizar(saldo)
      }));
    }

    if (snapshotAutorizado) {
      acoes.push(el('section', { class: 'card saldos__secao' }, [
        el('h2', { class: 'card__title', text: 'Snapshot autorizado' }),
        criarIndicatorCard({
          rotulo: 'Valor registrado na autorização',
          valor: snapshotAutorizado.valorTotal,
          formato: 'moeda',
          destaque: true
        }),
        el('p', {
          class: 'saldos__nota',
          text: 'Este valor e os produtos do demonstrativo correspondem ao snapshot persistido no momento da autorização; os indicadores acima continuam mostrando o saldo recalculado atual.'
        }),
        el('button', {
          type: 'button',
          class: 'btn btn--secondary',
          text: 'Abrir demonstrativo da autorização',
          onClick: () => abrirDetalhePagamento(snapshotAutorizado.id, snapshotAutorizado)
        })
      ]));
    }

    substituirConteudo(resultado, [
      identificacao,
      indicadores,
      secaoTabela,
      avisoSnapshot,
      ...acoes
    ]);
  }

  async function autorizar(saldo) {
    if (autorizando || !(Number(saldo.totalEntregas) > 0) || saldo.pago) return;
    autorizando = true;
    let pagamentoCriado = null;

    try {
      const confirmado = await confirmarAcao({
        titulo: 'Autorizar saldo',
        mensagem: `Autorizar o saldo de ${textoOuTraco(saldo.agricultorNome)}?`,
        detalhe: `Período: ${nomeDoMes(saldo.mes)} de ${saldo.ano}. Valor total: ${formatarBRL(saldo.valorTotal)}. Esta operação registra uma autorização no sistema e não realiza pagamento financeiro.`,
        rotuloConfirmar: 'Autorizar saldo',
        aoConfirmar: async () => {
          try {
            pagamentoCriado = await autorizarSaldo(saldo.agricultorId, saldo.mes, saldo.ano);
            return pagamentoCriado;
          } catch (erro) {
            if (erro && (erro.status === 404 || erro.status === 409)) {
              await consultar({ ...ultimaConsulta });
            }
            throw new Error(mensagemErroAutorizacao(erro));
          }
        }
      });

      if (!confirmado) return;

      mostrarToast('Autorização registrada. O pagamento financeiro não foi realizado.');
      await consultar({
        agricultorId: String(saldo.agricultorId),
        mes: saldo.mes,
        ano: saldo.ano
      }, pagamentoCriado);
      abrirDetalhePagamento(pagamentoCriado && pagamentoCriado.id, pagamentoCriado);
    } finally {
      autorizando = false;
    }
  }

  function mensagemErroAutorizacao(erro) {
    if (!erro || !Number.isInteger(erro.status)) {
      return erro && erro.message ? erro.message : 'Não foi possível autorizar o saldo.';
    }
    if (erro.status === 403) return 'Acesso negado para autorizar este saldo.';
    if (erro.status === 404) {
      return erro.message && erro.message !== 'Erro 404'
        ? erro.message
        : 'O agricultor ou o responsável pela autorização não foi encontrado.';
    }
    if (erro.status === 409) {
      return erro.message && erro.message !== 'Erro 409'
        ? erro.message
        : 'Houve um conflito; o estado do período pode ter mudado. O saldo foi atualizado.';
    }
    if (erro.status === 400) return erro.message || 'Não foi possível autorizar este saldo.';
    return erro.message || 'Não foi possível autorizar o saldo.';
  }

  function renderizarPeriodo(mes, ano, saldos) {
    if (saldos.length === 0) {
      substituirConteudo(
        resultado,
        criarListState({
          estado: 'vazio',
          mensagem: 'Nenhum recebimento no período.',
          detalhe: `Não há saldos calculados para ${nomeDoMes(mes)} de ${ano}.`
        })
      );
      return;
    }

    const tabela = criarDataTable({
      colunas: [
        { chave: 'agricultorNome', rotulo: 'Agricultor' },
        { chave: 'cpf', rotulo: 'CPF', formatar: (linha) => formatarDocumento(linha.cpf) },
        { chave: 'numeroDap', rotulo: 'Nº DAP', formatar: (linha) => textoOuTraco(linha.numeroDap) },
        {
          chave: 'totalEntregas',
          rotulo: 'Entregas',
          alinhamento: 'fim',
          formatar: (linha) => formatarQuantidade(linha.totalEntregas)
        },
        {
          chave: 'quantidadeTotalKg',
          rotulo: 'Quantidade',
          alinhamento: 'fim',
          formatar: (linha) => formatarQuantidade(linha.quantidadeTotalKg, { unidade: 'kg' })
        },
        {
          chave: 'valorTotal',
          rotulo: 'Valor total',
          alinhamento: 'fim',
          formatar: (linha) => formatarBRL(linha.valorTotal)
        },
        {
          chave: 'situacao',
          rotulo: 'Situação',
          formatar: (linha) => el('span', {
            class: `badge${linha.pago ? ' badge--success' : ''}`,
            text: linha.pago
              ? `Saldo autorizado${linha.dataPagamento ? ' em ' + formatarData(linha.dataPagamento) : ''}`
              : 'Aguardando autorização'
          })
        }
      ],
      linhas: saldos,
      vazio: 'Nenhum saldo encontrado no período.',
      larguraMinima: 900
    });

    const identificacao = el('header', { class: 'saldos__identificacao' }, [
      el('p', { class: 'saldos__orgao', text: 'Integra PMAA · Programa Municipal de Aquisição de Alimentos' }),
      el('h2', { text: 'Visão geral do período' }),
      el('p', { class: 'saldos__referencia', text: `${nomeDoMes(mes)} de ${ano}` })
    ]);

    substituirConteudo(resultado, [
      identificacao,
      el('section', { class: 'card saldos__secao' }, [
        el('h2', { class: 'card__title', text: 'Saldos por agricultor' }),
        tabela.elemento
      ]),
      el('p', {
        class: 'saldos__nota',
        text: 'Esta visão geral usa os saldos recalculados pelo backend. A situação indica se existe uma autorização no período; não confirma pagamento financeiro.'
      })
    ]);
  }

  function validarSaldo(saldo) {
    if (!saldo || typeof saldo !== 'object' || Array.isArray(saldo)) {
      throw new Error('A resposta do saldo individual é inválida.');
    }
  }
}
