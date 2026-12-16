package com.barcarena.integrapmaa.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record ProdutoAtualizacaoDTO(
        @NotBlank(message = "Nome do produto e obrigatorio")
        String nome,

        @NotNull(message = "Preco e obrigatorio")
        @Positive(message = "Preco deve ser maior que zero")
        BigDecimal precoKg
) {}
