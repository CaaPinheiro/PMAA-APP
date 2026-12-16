package com.barcarena.integrapmaa.dto;

public record ItemEntregaAgricultorRespostaDTO(
        Long id,
        ProdutoRespostaDTO produto,
        double quantidadeKg,
        double precoPraticado
) {}
