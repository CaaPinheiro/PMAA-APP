package com.barcarena.integrapmaa.dto;

import java.math.BigDecimal;

public record ProdutoRespostaDTO(
        Long id,
        String nome,
        BigDecimal precoKg,
        boolean ativo
) {}
