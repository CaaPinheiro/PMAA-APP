package com.barcarena.integrapmaa.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.Valid;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Contrato de entrada para registro de recebimento do agricultor (RF06).
 * Relacionamentos sao referenciados apenas pelo identificador; o responsavel
 * pelo registro e obtido da sessao autenticada, nunca do payload.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record EntregaAgricultorCriacaoDTO(
        @Valid
        AgricultorReferencia agricultor,

        LocalDate dataEntrega,

        @Valid
        List<ItemCriacao> itens
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record AgricultorReferencia(Long id) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ItemCriacao(
            @Valid
            ProdutoReferenciaDTO produto,
            BigDecimal quantidadeKg
    ) {}
}
