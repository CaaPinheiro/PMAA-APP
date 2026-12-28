import { el } from '../../../shared/utils/dom.js';
import { criarFormSection } from '../../../shared/components/form-section.js';
import { abrirModal } from '../../../shared/components/modal.js';
import { formatarDocumento } from '../../../shared/utils/formatters.js';
import { paraISO } from '../../../shared/utils/dates.js';
import { criarEditorItens } from './recebimentos.itens.js';
import { criarRecebimento } from './recebimentos.service.js';
import { mensagemDapVencida } from './recebimentos.dap.js';

export function abrirFormularioRecebimento({
  agricultores = [],
  produtos = [],
  usuario = null,
  aoSalvo = null
} = {}) {
  const agricultor = select({
    id: 'nota-agricultor',
    rotulo: 'Agricultor',
    placeholder: agricultores.length ? 'Selecione o agricultor...' : 'Nenhum agricultor ativo',
    opcoes: agricultores.map((item) => ({
      valor: String(item.id),
      rotulo: item.nome
    })),
    required: true
  });

  const data = el('input', {
    id: 'nota-data',
    type: 'date',
    class: 'field__control',
    required: true,
    value: paraISO(new Date())
  });

  const cpf = campoLeitura('nota-cpf');
  const uf = campoLeitura('nota-uf');
  const municipio = campoLeitura('nota-municipio');
  const avisoDap = el('p', {
    class: 'alert alert--warning recebimentos-form__aviso-dap',
    role: 'status',
    hidden: true
  });
  const responsavelInfo = el('p', {
    class: 'field__hint',
    text: usuario && usuario.nome
      ? `O recebimento será registrado na sessão de ${usuario.nome}.`
      : 'O recebimento será associado ao usuário autenticado.'
  });

  const editor = criarEditorItens({ produtos });

  agricultor.addEventListener('change', atualizarIdentificacao);

  const conteudo = el('div', { class: 'recebimentos-form' }, [
    criarFormSection({
      titulo: 'Dados do recebimento',
      icone: 'recebimentos',
      conteudo: [
        el('div', { class: 'recebimentos-form__grade' }, [
          campo('Agricultor *', agricultor),
          campo('Data do recebimento *', data)
        ]),
        avisoDap,
        el('div', { class: 'recebimentos-form__grade recebimentos-form__grade--tres' }, [
          campo('CPF', cpf),
          campo('UF', uf),
          campo('Município', municipio)
        ]),
        el('div', { class: 'field' }, [
          el('span', { class: 'field__label', text: 'Recebido por' }),
          responsavelInfo
        ])
      ]
    }),
    criarFormSection({
      titulo: 'Produtos recebidos',
      icone: 'produtos',
     descricao: 'Selecione os produtos e informe as quantidades em kg. Cada produto pode aparecer apenas uma vez.',
      conteudo: [editor.elemento]
    })
  ]);

  abrirModal({
    titulo: 'Adicionar nota',
    descricao: 'Informações do agricultor e produtos recebidos.',
    largura: 'larga',
    conteudo,
    acoes: [
      {
        rotulo: 'Cancelar',
        variante: 'secundaria',
        aoAcionar: (contexto) => contexto.fechar()
      },
      {
        rotulo: 'Salvar nota',
        variante: 'primaria',
        fecharAoAcionar: false,
        aoAcionar: async (contexto) => {
          contexto.limparErro();

          const mensagem = validar();
          if (mensagem) {
            contexto.mostrarErro(mensagem);
            return;
          }

          contexto.definirProcessando(true);
          try {
            const criado = await criarRecebimento({
              agricultor: { id: Number(agricultor.value) },
              dataEntrega: data.value,
              itens: editor.obterItens().map((item) => ({
                produto: { id: item.produtoId },
                quantidadeKg: item.quantidadeKg
              }))
            });
            contexto.fechar();
            if (aoSalvo) aoSalvo(criado);
          } catch (erro) {
            contexto.definirProcessando(false);
            contexto.mostrarErro(
              erro && erro.message ? erro.message : 'Não foi possível salvar a nota.'
            );
          }
        }
      }
    ]
  });

  function validar() {
    if (!agricultor.value) return 'Selecione o agricultor.';
    if (!data.value) return 'Informe a data do recebimento.';
    return editor.validar();
  }

  function atualizarIdentificacao() {
    const selecionado = agricultores.find((item) => Number(item.id) === Number(agricultor.value));
    cpf.value = selecionado ? formatarDocumento(selecionado.cpf) : '';
    uf.value = selecionado && selecionado.endereco ? selecionado.endereco.uf || '' : '';
    municipio.value = selecionado && selecionado.endereco ? selecionado.endereco.cidade || '' : '';
    const aviso = mensagemDapVencida(selecionado);
    avisoDap.textContent = aviso || '';
    avisoDap.hidden = !aviso;
  }
}

function campo(rotulo, controle) {
  return el('div', { class: 'field' }, [
    el('label', { class: 'field__label', for: controle.id, text: rotulo }),
    controle
  ]);
}

function campoLeitura(id) {
  const input = el('input', {
    id,
    type: 'text',
    class: 'field__control',
    readonly: true,
    'aria-readonly': 'true'
  });
  return input;
}

function select({ id, rotulo, placeholder, opcoes, required = false }) {
  const controle = el('select', {
    id,
    class: 'field__control',
    'aria-label': rotulo,
    required
  });

  controle.appendChild(el('option', { value: '', text: placeholder }));
  opcoes.forEach((opcao) => {
    controle.appendChild(el('option', { value: opcao.valor, text: opcao.rotulo }));
  });

  return controle;
}
