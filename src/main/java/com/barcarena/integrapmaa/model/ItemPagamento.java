package com.barcarena.integrapmaa.model;

import com.barcarena.integrapmaa.util.PrecisaoDecimal;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.math.BigDecimal;

/** Item imutavel do demonstrativo autorizado, independente dos cadastros atuais. */
@Entity
@Table(name = "itens_pagamento")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ItemPagamento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pagamento_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Pagamento pagamento;

    @Column(name = "produto_origem_id")
    private Long produtoId;

    @Column(name = "nome_produto_snapshot", nullable = false)
    private String nomeProduto;

    @Column(name = "quantidade_kg", nullable = false, precision = 12,
            scale = PrecisaoDecimal.ESCALA_QUANTIDADE)
    private BigDecimal quantidadeKg;

    @Column(name = "preco_unitario", nullable = false, precision = 12,
            scale = PrecisaoDecimal.ESCALA_PRECO)
    private BigDecimal precoUnitario;

    @Column(nullable = false, precision = 12, scale = PrecisaoDecimal.ESCALA_MONETARIA)
    private BigDecimal subtotal;
}
