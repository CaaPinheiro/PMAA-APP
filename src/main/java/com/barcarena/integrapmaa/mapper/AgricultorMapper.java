package com.barcarena.integrapmaa.mapper;

import com.barcarena.integrapmaa.dto.AgricultorAtualizacaoDTO;
import com.barcarena.integrapmaa.dto.AgricultorCriacaoDTO;
import com.barcarena.integrapmaa.dto.AgricultorConsultaDTO;
import com.barcarena.integrapmaa.dto.EnderecoDTO;
import com.barcarena.integrapmaa.dto.ProdutoReferenciaDTO;
import com.barcarena.integrapmaa.dto.ProdutoRespostaDTO;
import com.barcarena.integrapmaa.model.Agricultor;
import com.barcarena.integrapmaa.model.Endereco;
import com.barcarena.integrapmaa.model.Produto;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Mapeamento entre os DTOs do modulo de Agricultores e as entidades JPA.
 */
@Component
public class AgricultorMapper {

    public Agricultor toAgricultor(AgricultorCriacaoDTO dto) {
        return Agricultor.builder()
                .nome(dto.nome())
                .cpf(dto.cpf())
                .email(dto.email())
                .telefone(dto.telefone())
                .numeroDap(dto.numeroDap())
                .validadeDap(dto.validadeDap())
                .endereco(toEndereco(dto.endereco()))
                .produtosFornecidos(toReferencias(dto.produtosFornecidos()))
                .observacoes(dto.observacoes())
                .build();
    }

    public Agricultor toAgricultor(AgricultorAtualizacaoDTO dto) {
        return Agricultor.builder()
                .nome(dto.nome())
                .email(dto.email())
                .telefone(dto.telefone())
                .numeroDap(dto.numeroDap())
                .validadeDap(dto.validadeDap())
                .endereco(toEndereco(dto.endereco()))
                .produtosFornecidos(toReferencias(dto.produtosFornecidos()))
                .produtosRemovidos(dto.produtosRemovidos() == null
                        ? null
                        : new LinkedHashSet<>(dto.produtosRemovidos()))
                .observacoes(dto.observacoes())
                .build();
    }

    public AgricultorConsultaDTO toAgricultorDTO(Agricultor agricultor) {
        return new AgricultorConsultaDTO(
                agricultor.getId(),
                agricultor.getNome(),
                agricultor.getCpf(),
                agricultor.getEmail(),
                agricultor.getTelefone(),
                agricultor.getNumeroDap(),
                agricultor.getValidadeDap(),
                agricultor.isDapVencida(),
                toEnderecoDTO(agricultor.getEndereco()),
                toProdutosDTO(agricultor.getProdutosFornecidos()),
                agricultor.getObservacoes(),
                agricultor.isAtivo());
    }

    private Endereco toEndereco(EnderecoDTO dto) {
        if (dto == null) {
            return null;
        }
        return Endereco.builder()
                .logradouro(dto.logradouro())
                .numero(dto.numero())
                .complemento(dto.complemento())
                .bairroComunidade(dto.bairroComunidade())
                .localidadeRegiao(dto.localidadeRegiao())
                .cidade(dto.cidade())
                .uf(dto.uf())
                .cep(dto.cep())
                .build();
    }

    private EnderecoDTO toEnderecoDTO(Endereco endereco) {
        if (endereco == null) {
            return null;
        }
        return new EnderecoDTO(
                endereco.getLogradouro(),
                endereco.getNumero(),
                endereco.getComplemento(),
                endereco.getBairroComunidade(),
                endereco.getLocalidadeRegiao(),
                endereco.getCidade(),
                endereco.getUf(),
                endereco.getCep());
    }

    /**
     * Converte as referencias recebidas em produtos com apenas o id preenchido.
     * Preserva elementos nulos para que o service aplique as regras de validacao
     * existentes (referencia nula, referencia sem id).
     */
    private Set<Produto> toReferencias(Set<ProdutoReferenciaDTO> referencias) {
        if (referencias == null) {
            return null;
        }
        Set<Produto> produtos = new LinkedHashSet<>();
        for (ProdutoReferenciaDTO referencia : referencias) {
            produtos.add(referencia == null ? null : Produto.builder().id(referencia.id()).build());
        }
        return produtos;
    }

    private List<ProdutoRespostaDTO> toProdutosDTO(Set<Produto> produtos) {
        if (produtos == null) {
            return List.of();
        }
        return produtos.stream()
                .map(produto -> new ProdutoRespostaDTO(
                        produto.getId(),
                        produto.getNome(),
                        produto.getPrecoKg(),
                        produto.isAtivo()))
                .toList();
    }
}
