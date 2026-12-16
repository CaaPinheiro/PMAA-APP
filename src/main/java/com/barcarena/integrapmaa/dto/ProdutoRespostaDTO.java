package com.barcarena.integrapmaa.dto;

public record ProdutoRespostaDTO(
        Long id,
        String nome,
        double precoKg,
        boolean ativo
) {}
