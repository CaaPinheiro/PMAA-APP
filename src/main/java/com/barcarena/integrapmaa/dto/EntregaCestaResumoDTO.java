package com.barcarena.integrapmaa.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record EntregaCestaResumoDTO(
        Long id,
        BeneficiarioResumo beneficiario,
        FuncionarioResumo registradoPor,
        LocalDate dataEntrega,
        Integer quantidadeCestas,
        Long quantidadeItens,
        BigDecimal totalKg
) {

    public EntregaCestaResumoDTO(Long id,
                                 Long beneficiarioId,
                                 String beneficiarioNome,
                                 String beneficiarioResponsavel,
                                 Long funcionarioId,
                                 String funcionarioNome,
                                 LocalDate dataEntrega,
                                 Integer quantidadeCestas,
                                 Long quantidadeItens,
                                 BigDecimal totalKg) {
        this(id,
                new BeneficiarioResumo(beneficiarioId, beneficiarioNome, beneficiarioResponsavel),
                funcionarioId == null ? null : new FuncionarioResumo(funcionarioId, funcionarioNome),
                dataEntrega,
                quantidadeCestas,
                quantidadeItens,
                totalKg);
    }

    public record BeneficiarioResumo(Long id, String nome, String responsavel) {}

    public record FuncionarioResumo(Long id, String nome) {}
}
