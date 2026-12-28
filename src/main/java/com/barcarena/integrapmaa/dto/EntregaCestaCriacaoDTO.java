package com.barcarena.integrapmaa.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.Valid;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Contrato de entrada para registro de entrega de cesta (RF04).
 * Relacionamentos sao referenciados apenas pelo identificador; o responsavel
 * pelo registro e obtido da sessao autenticada, nunca do payload.
 *
 * A quantidade de cestas e recebida como decimal para permitir rejeitar
 * valores fracionados (ex.: 1.5) em vez de te-los truncados na desserializacao.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record EntregaCestaCriacaoDTO(
        @Valid
        BeneficiarioReferencia beneficiario,

        LocalDate dataEntrega,

        BigDecimal quantidadeCestas,

        @Valid
        List<ItemCriacao> itens
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record BeneficiarioReferencia(Long id) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ItemCriacao(
            @Valid
            ProdutoReferenciaDTO produto,
            BigDecimal quantidadeKg
    ) {}
}
