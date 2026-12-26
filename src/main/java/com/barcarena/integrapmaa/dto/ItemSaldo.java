package com.barcarena.integrapmaa.dto;

import java.math.BigDecimal;

/**
 * RF05 - Linha do saldo mensal: quantidade entregue de um produto,
 * o preco praticado e o valor a receber por esse item.
 */
public record ItemSaldo(
        Long produtoId,
        String produto,
        BigDecimal quantidadeKg,
        BigDecimal precoUnitario,
        BigDecimal subtotal
) {
    public ItemSaldo(String produto, BigDecimal quantidadeKg, BigDecimal precoUnitario, BigDecimal subtotal) {
        this(null, produto, quantidadeKg, precoUnitario, subtotal);
    }
}
