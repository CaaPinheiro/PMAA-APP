import { el, substituirConteudo } from '../../shared/utils/dom.js';
import { criarFormSection } from '../../shared/components/form-section.js';
import { abrirModal } from '../../shared/components/modal.js';
import { criarAgricultor, atualizarAgricultor } from './agricultores.service.js';

/**
 * Modal de inclusão/edição de agricultor.
 *
 * Reaproveita o modal do Design System e mantém as regras do backend.
 *
 * Produtos ativos são escolhidos no catálogo; sua ausência de
 * `produtosFornecidos` remove o vínculo. Vínculos com produtos inativos já
 * existentes são exibidos em seção própria e só podem ser removidos
 * explicitamente, por `produtosRemovidos` (o produto em si nunca é excluído).
 *
 * @param {{
 *   agricultor?: object|null,
 *   produtos?: object[],
 *   aoSalvo?: (() => void)|null
 * }} opcoes
 */
export function abrirFormularioAgricultor({ agricultor = null, produtos = [], aoSalvo = null } = {}) {
  const edicao = Boolean(agricultor);

  const inativosVinculados = (agricultor?.produtosFornecidos || [])
    .filter((produto) => produto && produto.ativo === false)
    .map((produto) => ({ id: Number(produto.id), nome: produto.nome }));
  const idsInativos = new Set(inativosVinculados.map((produto) => produto.id));
  const produtosRemovidos = new Set();

  const nome = campoTexto({ id: 'agr-nome', maxlength: 150, required: true, valor: agricultor?.nome });
  const cpf = campoTexto({
    id: 'agr-cpf',
    maxlength: 14,
    required: !edicao,
    valor: agricultor?.cpf,
    placeholder: '000.000.000-00',
    desabilitado: edicao
  });
  const telefone = campoTexto({ id: 'agr-telefone', maxlength: 20, valor: agricultor?.telefone, placeholder: '(91) 90000-0000' });
  const email = campoTexto({ id: 'agr-email', type: 'email', maxlength: 120, valor: agricultor?.email });
  const numeroDap = campoTexto({ id: 'agr-dap', maxlength: 40, required: true, valor: agricultor?.numeroDap });
  const validadeDap = campoTexto({ id: 'agr-validade', type: 'date', required: true, valor: agricultor?.validadeDap });

  const bairroComunidade = campoTexto({ id: 'agr-bairro-comunidade', valor: agricultor?.endereco?.bairroComunidade, placeholder: 'Ex.: Centro'});
  const cidade = campoTexto({ id: 'agr-cidade', valor: agricultor?.endereco?.cidade || 'Barcarena' });
  const uf = campoTexto({ id: 'agr-uf', maxlength: 2, valor: agricultor?.endereco?.uf || 'PA' });

  const observacoes = el('textarea', {
    id: 'agr-observacoes',
    class: 'field__control',
    maxlength: 500,
    rows: 2
  });
  observacoes.value = agricultor?.observacoes || '';

  const produtosAtivos = produtos.filter((produto) => !idsInativos.has(Number(produto.id)));

  const seletorProdutos = el('select', {
    id: 'agr-produtos',
    class: 'field__control',
    multiple: true,
    size: String(Math.min(Math.max(produtosAtivos.length, 3), 6))
  });
  produtosAtivos.forEach((produto) => {
    seletorProdutos.appendChild(el('option', { value: String(produto.id), text: produto.nome }));
  });
  const selecionados = new Set((agricultor?.produtosFornecidos || []).map((produto) => Number(produto.id)));
  Array.from(seletorProdutos.options).forEach((opcao) => {
    if (selecionados.has(Number(opcao.value))) opcao.selected = true;
  });

  const listaInativos = el('div', { class: 'agricultores-form__inativos' });
  const areaRemovidos = el('div', { class: 'agricultores-form__removidos' });

  renderizarInativos();

  function renderizarInativos() {
    const mantidos = inativosVinculados.filter((produto) => !produtosRemovidos.has(produto.id));
    const removidos = inativosVinculados.filter((produto) => produtosRemovidos.has(produto.id));

    substituirConteudo(
      listaInativos,
      mantidos.length
        ? mantidos.map(linhaInativoVinculado)
        : el('p', { class: 'field__hint', text: 'Nenhum produto inativo vinculado.' })
    );

    areaRemovidos.hidden = removidos.length === 0;
    substituirConteudo(
      areaRemovidos,
      removidos.length
        ? [
            el('p', { class: 'agricultores-form__grupo-titulo', text: 'Remoções pendentes (aplicadas ao salvar)' }),
            ...removidos.map(linhaInativoRemovido)
          ]
        : null
    );
  }

  function linhaInativoVinculado(produto) {
    return el('div', { class: 'agricultores-form__produto-inativo' }, [
      el('span', { class: 'agricultores-form__produto-nome', text: produto.nome }),
      el('span', { class: 'badge', text: 'Inativo' }),
      el('button', {
        type: 'button',
        class: 'btn btn--secondary btn--sm',
        text: 'Remover vínculo',
        onClick: () => {
          produtosRemovidos.add(produto.id);
          renderizarInativos();
        }
      })
    ]);
  }

  function linhaInativoRemovido(produto) {
    return el('div', { class: 'agricultores-form__produto-inativo agricultores-form__produto-removido' }, [
      el('span', { class: 'agricultores-form__produto-nome', text: produto.nome }),
      el('span', { class: 'badge badge--danger', text: 'Vínculo removido' }),
      el('button', {
        type: 'button',
        class: 'btn btn--secondary btn--sm',
        text: 'Desfazer',
        onClick: () => {
          produtosRemovidos.delete(produto.id);
          renderizarInativos();
        }
      })
    ]);
  }

  const conteudo = el('div', { class: 'agricultores-form' }, [
    criarFormSection({
      titulo: 'Dados do agricultor',
      icone: 'agricultores',
      conteudo: [
        campo('Nome completo *', nome),
        campo('CPF *', cpf, edicao ? 'O CPF não pode ser alterado após o cadastro.' : null),
        campo('Telefone', telefone),
        campo('E-mail', email)
      ]
    }),
    criarFormSection({
      titulo: 'DAP',
      conteudo: [
        campo('Número da DAP *', numeroDap),
        campo('Validade da DAP *', validadeDap)
      ]
    }),
    criarFormSection({
      titulo: 'Endereço',
      conteudo: [
        campo('Bairro/Comunidade', bairroComunidade),
        campo('Cidade', cidade),
        campo('UF', uf)
      ]
    }),
    criarFormSection({
      titulo: 'Produtos fornecidos',
      descricao: 'Selecione os produtos ativos fornecidos. Use Ctrl/Cmd para vários.',
      conteudo: [campo('Produtos ativos', seletorProdutos)]
    }),
    inativosVinculados.length
      ? criarFormSection({
          titulo: 'Vínculos com produtos inativos',
          descricao:
            'Produtos desativados no catálogo. Remover o vínculo não exclui o produto do cadastro nem altera entregas, notas ou históricos já registrados.',
          conteudo: [listaInativos, areaRemovidos]
        })
      : null,
    criarFormSection({
      titulo: 'Observações',
      conteudo: [campo('Observações', observacoes)]
    })
  ]);

  abrirModal({
    titulo: edicao ? 'Editar agricultor' : 'Novo agricultor',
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
          const mensagem = validar(dados, edicao);
          if (mensagem) {
            contexto.mostrarErro(mensagem);
            return;
          }

          contexto.definirProcessando(true);
          try {
            if (edicao) await atualizarAgricultor(agricultor.id, dados);
            else await criarAgricultor(dados);
            contexto.fechar();
            if (aoSalvo) aoSalvo();
          } catch (erro) {
            contexto.definirProcessando(false);
            contexto.mostrarErro(erro && erro.message ? erro.message : 'Não foi possível salvar o agricultor.');
          }
        }
      }
    ]
  });

  function coletar() {
    const idsAtivos = [
      ...new Set(
        Array.from(seletorProdutos.selectedOptions)
          .map((opcao) => Number(opcao.value))
          .filter((id) => !produtosRemovidos.has(id))
      )
    ];

    const dados = {
      nome: nome.value.trim(),
      email: email.value.trim(),
      telefone: telefone.value.trim(),
      numeroDap: numeroDap.value.trim(),
      validadeDap: validadeDap.value,
      observacoes: observacoes.value.trim(),
      endereco: {
        bairroComunidade: bairroComunidade.value.trim(),
        cidade: cidade.value.trim(),
        uf: uf.value.trim().toUpperCase()
      },
      produtosFornecidos: idsAtivos.map((id) => ({ id }))
    };

    if (!edicao) {
      dados.cpf = cpf.value.trim();
    } else {
      dados.produtosRemovidos = [...produtosRemovidos].filter((id) => !idsAtivos.includes(id));
    }

    return dados;
  }
}

function campo(rotulo, controle, dica = null) {
  return el('div', { class: 'field' }, [
    el('label', { class: 'field__label', for: controle.id, text: rotulo }),
    controle,
    dica ? el('span', { class: 'field__hint', text: dica }) : null
  ]);
}

function campoTexto({ id, type = 'text', maxlength = null, required = false, valor = '', placeholder = null, desabilitado = false }) {
  return el('input', {
    id,
    type,
    class: 'field__control',
    maxlength,
    required,
    placeholder,
    disabled: desabilitado,
    value: valor || ''
  });
}

function validar(dados, edicao) {
  if (!dados.nome) return 'Informe o nome do agricultor.';
  if (!edicao && !dados.cpf) return 'Informe o CPF.';
  if (!dados.numeroDap) return 'Informe o número da DAP.';
  if (!dados.validadeDap) return 'Informe a validade da DAP.';
  if (dados.email && dados.email.length > 120) return 'E-mail deve ter no máximo 120 caracteres.';
  if (dados.telefone && dados.telefone.length > 20) return 'Telefone deve ter no máximo 20 caracteres.';
  return null;
}
