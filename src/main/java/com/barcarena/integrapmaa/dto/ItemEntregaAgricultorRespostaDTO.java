package com.barcarena.integrapmaa.dto;

import java.math.BigDecimal;

public record ItemEntregaAgricultorRespostaDTO(
        Long id,
        ProdutoRespostaDTO produto,
        BigDecimal quantidadeKg,
        BigDecimal precoPraticado
) {}
