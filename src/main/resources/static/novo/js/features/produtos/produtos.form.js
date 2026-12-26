import { el } from '../../shared/utils/dom.js';
import { abrirModal } from '../../shared/components/modal.js';
import { criarFormSection } from '../../shared/components/form-section.js';
import { formatarBRL } from '../../shared/utils/money.js';
import { obrigatorio, validarCampos } from '../../shared/utils/validators.js';
import { atualizarProduto, criarProduto } from './produtos.service.js';

/**
 * Abre o formulário de inclusão ou edição de produto.
 *
 * @param {{ produto?: object|null, aoSalvo?: (() => void)|null }} opcoes
 */
export function abrirFormularioProduto({ produto = null, aoSalvo = null } = {}) {
  const edicao = Boolean(produto);
  const nome = el('input', {
    id: 'produto-nome',
    type: 'text',
    class: 'field__control',
    maxlength: 120,
    required: true,
    autocomplete: 'off',
    value: produto?.nome || ''
  });
  const precoKg = el('input', {
    id: 'produto-preco-kg',
    type: 'text',
    class: 'field__control',
    inputMode: 'decimal',
    maxlength: 16,
    required: true,
    placeholder: '0,00',
    value: produto ? String(produto.precoKg).replace('.', ',') : ''
  });
  const precoFormatado = el('span', {
    class: 'field__hint',
    text: produto ? formatarBRL(produto.precoKg) : 'Informe o valor em reais, com até duas casas decimais.'
  });

  precoKg.addEventListener('input', () => {
    const valor = precoKg.value.trim();
    precoFormatado.textContent = precoValido(valor)
      ? formatarBRL(Number(valor.replace(',', '.')))
      : 'Informe o valor em reais, com até duas casas decimais.';
  });

  const campos = [
    criarFormSection({
      titulo: 'Dados do produto',
      icone: 'produtos',
      descricao: edicao
        ? 'A alteração do nome pode afetar como o produto aparece em referências históricas.'
        : 'O produto será cadastrado como ativo e ficará disponível para novos registros.',
      conteudo: [
        campo('Nome *', nome, 'Máximo de 120 caracteres.'),
        campo('Preço por kg (R$) *', precoKg, precoFormatado)
      ]
    })
  ];

  abrirModal({
    titulo: edicao ? 'Editar produto' : 'Novo produto',
    conteudo: el('div', { class: 'produto-form' }, campos),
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
          const dados = {
            nome: nome.value.trim(),
            precoKg: precoKg.value.trim()
          };
          const erros = validarCampos({
            nome: {
              valor: dados.nome,
              regras: [obrigatorio, (valor) => String(valor).length <= 120],
              mensagem: 'Informe o nome do produto, com no máximo 120 caracteres.'
            },
            precoKg: {
              valor: dados.precoKg,
              regras: [obrigatorio, precoValido],
              mensagem: 'Informe um preço maior que zero, com até duas casas decimais.'
            }
          });
          const mensagem = Object.values(erros)[0];
          if (mensagem) {
            contexto.mostrarErro(mensagem);
            return;
          }

          const payload = {
            nome: dados.nome,
            precoKg: Number(dados.precoKg.replace(',', '.'))
          };

          contexto.definirProcessando(true);
          try {
            if (edicao) await atualizarProduto(produto.id, payload);
            else await criarProduto(payload);
            contexto.fechar();
            if (aoSalvo) await aoSalvo();
          } catch (erro) {
            contexto.definirProcessando(false);
            contexto.mostrarErro(erro && erro.message ? erro.message : 'Não foi possível salvar o produto.');
          }
        }
      }
    ]
  });
}

function campo(rotulo, controle, dica = null) {
  return el('div', { class: 'field' }, [
    el('label', { class: 'field__label', for: controle.id, text: rotulo }),
    controle,
    dica
      ? (dica instanceof Node ? dica : el('span', { class: 'field__hint', text: dica }))
      : null
  ]);
}

function precoValido(valor) {
  const texto = String(valor ?? '').trim();
  if (!/^\d+(?:[.,]\d{1,2})?$/.test(texto)) return false;
  const numero = Number(texto.replace(',', '.'));
  return Number.isFinite(numero) && numero > 0;
}
