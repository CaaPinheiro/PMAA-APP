package com.barcarena.integrapmaa.mapper;

import com.barcarena.integrapmaa.dto.ProdutoAtualizacaoDTO;
import com.barcarena.integrapmaa.dto.ProdutoCriacaoDTO;
import com.barcarena.integrapmaa.dto.ProdutoRespostaDTO;
import com.barcarena.integrapmaa.model.Produto;
import org.springframework.stereotype.Component;

@Component
public class ProdutoMapper {

    public Produto toProduto(ProdutoCriacaoDTO dto) {
        return Produto.builder()
                .nome(dto.nome())
                .precoKg(dto.precoKg())
                .build();
    }

    public Produto toProduto(ProdutoAtualizacaoDTO dto) {
        return Produto.builder()
                .nome(dto.nome())
                .precoKg(dto.precoKg())
                .build();
    }

    public ProdutoRespostaDTO toProdutoRespostaDTO(Produto produto) {
        return new ProdutoRespostaDTO(
                produto.getId(),
                produto.getNome(),
                produto.getPrecoKg(),
                produto.isAtivo());
    }
}
