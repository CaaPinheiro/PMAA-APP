package com.barcarena.integrapmaa.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record EntregaCestaDetalheDTO(
        Long id,
        BeneficiarioDetalhe beneficiario,
        FuncionarioResumoDTO registradoPor,
        LocalDate dataEntrega,
        Integer quantidadeCestas,
        List<ItemResposta> itens
) {

    public record BeneficiarioDetalhe(
            Long id,
            String nome,
            String responsavel,
            boolean ativo
    ) {}

    public record ProdutoDetalhe(
            Long id,
            String nome,
            boolean ativo
    ) {}

    public record ItemResposta(
            Long id,
            ProdutoDetalhe produto,
            BigDecimal quantidadeKg
    ) {}
}
