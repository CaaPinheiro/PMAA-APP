package com.barcarena.integrapmaa.dto;

import java.math.BigDecimal;
import java.util.List;

/** RF08 - Distribuicao mensal recebida por uma entidade beneficiaria. */
public record DistribuicaoBeneficiario(
        Long beneficiarioId,
        String beneficiarioNome,
        String responsavel,
        int totalEntregas,
        int totalCestas,
        List<ItemDistribuicao> itens,
        BigDecimal quantidadeTotalKg
) {
    /** Linha da distribuicao: produto e quantidade, sem valores financeiros. */
    public record ItemDistribuicao(String produto, BigDecimal quantidadeKg) {}
}
