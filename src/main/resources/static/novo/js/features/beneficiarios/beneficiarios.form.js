import { el } from '../../shared/utils/dom.js';
import { abrirModal } from '../../shared/components/modal.js';
import { criarFormSection } from '../../shared/components/form-section.js';
import { obrigatorio, validarCampos } from '../../shared/utils/validators.js';
import { FAIXAS_ETARIAS, TIPOS_REFEICAO } from './beneficiarios.constants.js';
import {
  atualizarBeneficiario,
  buscarBeneficiario,
  criarBeneficiario
} from './beneficiarios.service.js';

const CAMPOS_ENDERECO = [
  { chave: 'logradouro', rotulo: 'Logradouro' },
  { chave: 'numero', rotulo: 'Número' },
  { chave: 'complemento', rotulo: 'Complemento' },
  { chave: 'bairroComunidade', rotulo: 'Bairro / comunidade' },
  { chave: 'cidade', rotulo: 'Cidade' },
  { chave: 'uf', rotulo: 'UF', maxlength: 2 },
  { chave: 'cep', rotulo: 'CEP' }
];

/**
 * Abre o formulário de inclusão ou edição de beneficiário.
 *
 * @param {{ beneficiario?: object|null, aoSalvo?: (() => void)|null }} opcoes
 */
export async function abrirFormularioBeneficiario({ beneficiario = null, aoSalvo = null } = {}) {
  let registro = beneficiario;

  if (registro) {
    registro = await buscarBeneficiario(registro.id);
  }

  const edicao = Boolean(registro);
  const nome = campoTexto({
    id: 'beneficiario-nome',
    maxlength: 150,
    required: true,
    valor: registro?.nome
  });
  const responsavel = campoTexto({
    id: 'beneficiario-responsavel',
    maxlength: 150,
    required: true,
    valor: registro?.responsavel
  });
  const email = campoTexto({
    id: 'beneficiario-email',
    maxlength: 120,
    autocomplete: 'email',
    valor: registro?.email
  });
  const telefone = campoTexto({
    id: 'beneficiario-telefone',
    maxlength: 20,
    autocomplete: 'tel',
    valor: registro?.telefone
  });

  const endereco = Object.fromEntries(
    CAMPOS_ENDERECO.map(({ chave, maxlength }) => [
      chave,
      campoTexto({
        id: 'beneficiario-endereco-' + chave,
        maxlength,
        autocomplete: autocompleteEndereco(chave),
        valor: registro?.endereco?.[chave]
      })
    ])
  );

  const publicoAtendido = criarOpcoesEnum({
    id: 'beneficiario-publico',
    rotulo: 'Público atendido',
    opcoes: FAIXAS_ETARIAS,
    selecionados: registro?.publicoAtendido
  });
  const refeicoesOfertadas = criarOpcoesEnum({
    id: 'beneficiario-refeicoes',
    rotulo: 'Refeições ofertadas',
    opcoes: TIPOS_REFEICAO,
    selecionados: registro?.refeicoesOfertadas
  });

  const conteudo = el('div', { class: 'beneficiario-form' }, [
    criarFormSection({
      titulo: 'Identificação',
      icone: 'beneficiarios',
      conteudo: [
        campo('Nome da entidade *', nome),
        campo('Responsável *', responsavel)
      ]
    }),
    criarFormSection({
      titulo: 'Contato',
      conteudo: [
        campo('E-mail', email),
        campo('Telefone', telefone)
      ]
    }),
    criarFormSection({
      titulo: 'Endereço',
      conteudo: CAMPOS_ENDERECO.map(({ chave, rotulo }) => campo(rotulo, endereco[chave]))
    }),
    criarFormSection({
      titulo: 'Público atendido',
      descricao: 'Selecione todas as faixas etárias atendidas.',
      conteudo: [publicoAtendido.elemento]
    }),
    criarFormSection({
      titulo: 'Refeições ofertadas',
      descricao: 'Selecione todos os tipos de refeição oferecidos.',
      conteudo: [refeicoesOfertadas.elemento]
    })
  ]);

  abrirModal({
    titulo: edicao ? 'Editar beneficiário' : 'Novo beneficiário',
    descricao: edicao
      ? 'Alterações no nome ou responsável também serão exibidas nas referências históricas.'
      : null,
    largura: 'larga',
    conteudo,
    acoes: [
      {
        rotulo: 'Cancelar',
        variante: 'secundaria',
        aoAcionar: (contexto) => contexto.fechar()
      },
      {
        rotulo: 'Salvar',
        variante: 'primaria',
        fecharAoAcionar: false,
        aoAcionar: async (contexto) => {
          contexto.limparErro();
          const dados = coletar();
          const erros = validarCampos({
            nome: {
              valor: dados.nome,
              regras: [obrigatorio, maximo(150)],
              mensagem: 'Informe o nome da entidade, com no máximo 150 caracteres.'
            },
            responsavel: {
              valor: dados.responsavel,
              regras: [obrigatorio, maximo(150)],
              mensagem: 'Informe o responsável, com no máximo 150 caracteres.'
            },
            email: {
              valor: dados.email,
              regras: [maximo(120)],
              mensagem: 'O e-mail deve ter no máximo 120 caracteres.'
            },
            telefone: {
              valor: dados.telefone,
              regras: [maximo(20)],
              mensagem: 'O telefone deve ter no máximo 20 caracteres.'
            },
            uf: {
              valor: dados.endereco.uf,
              regras: [maximo(2)],
              mensagem: 'A UF deve ter no máximo 2 caracteres.'
            }
          });
          const mensagem = Object.values(erros)[0];
          if (mensagem) {
            contexto.mostrarErro(mensagem);
            return;
          }

          contexto.definirProcessando(true);
          try {
            if (edicao) await atualizarBeneficiario(registro.id, dados);
            else await criarBeneficiario(dados);
            contexto.fechar();
            if (aoSalvo) await aoSalvo();
          } catch (erro) {
            contexto.definirProcessando(false);
            contexto.mostrarErro(
              erro && erro.message ? erro.message : 'Não foi possível salvar o beneficiário.'
            );
          }
        }
      }
    ]
  });

  function coletar() {
    return {
      nome: nome.value.trim(),
      responsavel: responsavel.value.trim(),
      email: email.value.trim(),
      telefone: telefone.value.trim(),
      endereco: Object.fromEntries(
        CAMPOS_ENDERECO.map(({ chave }) => [
          chave,
          chave === 'uf' ? endereco[chave].value.trim().toUpperCase() : endereco[chave].value.trim()
        ])
      ),
      publicoAtendido: publicoAtendido.valores(),
      refeicoesOfertadas: refeicoesOfertadas.valores()
    };
  }
}

function campo(rotulo, controle) {
  return el('div', { class: 'field' }, [
    el('label', { class: 'field__label', for: controle.id, text: rotulo }),
    controle
  ]);
}

function campoTexto({ id, maxlength = null, required = false, autocomplete = null, valor = '' }) {
  return el('input', {
    id,
    type: 'text',
    class: 'field__control',
    maxlength,
    required,
    autocomplete,
    value: valor || ''
  });
}

function criarOpcoesEnum({ id, rotulo, opcoes, selecionados = [] }) {
  const valoresSelecionados = new Set(Array.isArray(selecionados) ? selecionados : []);
  const opcoesHtml = opcoes.map(({ valor, rotulo: texto }) =>
    el('label', { class: 'field__hint' }, [
      el('input', {
        type: 'checkbox',
        name: id,
        value: valor,
        checked: valoresSelecionados.has(valor)
      }),
      document.createTextNode(' ' + texto)
    ])
  );

  const grupo = el('div', { class: 'field', role: 'group', 'aria-label': rotulo }, [
    el('span', { class: 'field__label', text: rotulo }),
    ...opcoesHtml
  ]);

  return {
    elemento: grupo,
    valores: () => Array.from(grupo.querySelectorAll('input:checked'), (input) => input.value)
  };
}

function maximo(limite) {
  return (valor) => String(valor ?? '').length <= limite;
}

function autocompleteEndereco(chave) {
  const valores = {
    logradouro: 'address-line1',
    numero: 'address-line2',
    complemento: 'address-line3',
    bairroComunidade: 'address-level3',
    cidade: 'address-level2',
    uf: 'address-level1',
    cep: 'postal-code'
  };
  return valores[chave] || null;
}
