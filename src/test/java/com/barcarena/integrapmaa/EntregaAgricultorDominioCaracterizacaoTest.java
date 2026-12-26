package com.barcarena.integrapmaa;

import com.barcarena.integrapmaa.model.EntregaAgricultor;
import com.barcarena.integrapmaa.model.ItemEntregaAgricultor;
import com.barcarena.integrapmaa.model.Produto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Caracteriza os calculos do dominio de recebimento. Nao depende de Spring:
 * documenta que os totais sao derivados dos itens e que o subtotal usa o preco
 * congelado ({@code precoPraticado}), nunca o preco atual do catalogo.
 */
class EntregaAgricultorDominioCaracterizacaoTest {

    private Produto produto(String nome, BigDecimal precoKg) {
        return Produto.builder().nome(nome).precoKg(precoKg).ativo(true).build();
    }

    private ItemEntregaAgricultor item(Produto produto, String quantidadeKg, String precoPraticado) {
        ItemEntregaAgricultor item = new ItemEntregaAgricultor();
        item.setProduto(produto);
        item.setQuantidadeKg(new BigDecimal(quantidadeKg));
        item.setPrecoPraticado(new BigDecimal(precoPraticado));
        return item;
    }

    private EntregaAgricultor entrega(ItemEntregaAgricultor... itens) {
        return EntregaAgricultor.builder().itens(List.of(itens)).build();
    }

    @Test
    @DisplayName("total em kg e a soma das quantidades de todos os itens")
    void totalKgSomaQuantidadesDosItens() {
        EntregaAgricultor entrega = entrega(
                item(produto("Macaxeira", new BigDecimal("4.50")), "10.000", "4.50"),
                item(produto("Banana", new BigDecimal("3.20")), "2.500", "3.20"));

        assertThat(entrega.calcularTotalKg()).isEqualByComparingTo("12.500");
    }

    @Test
    @DisplayName("valor total e a soma de quantidade x preco praticado")
    void valorTotalUsaPrecoPraticado() {
        EntregaAgricultor entrega = entrega(
                item(produto("Macaxeira", new BigDecimal("4.50")), "10.000", "4.50"),
                item(produto("Banana", new BigDecimal("3.20")), "2.500", "3.20"));

        // 10 * 4.5 + 2.5 * 3.2 = 45 + 8 = 53
        assertThat(entrega.calcularValorTotal()).isEqualByComparingTo("53.00");
    }

    @Test
    @DisplayName("subtotal do item ignora o preco atual do catalogo quando o preco praticado difere")
    void subtotalIgnoraPrecoAtualDoCatalogo() {
        Produto produto = produto("Macaxeira", BigDecimal.valueOf(99.9));
        ItemEntregaAgricultor item = item(produto, "2.000", "4.50");

        assertThat(item.calcularSubtotal()).isEqualByComparingTo("9.00");
        assertThat(entrega(item).calcularValorTotal()).isEqualByComparingTo("9.00");
    }

    @Test
    @DisplayName("entrega sem itens tem total zero")
    void entregaSemItensTemTotalZero() {
        EntregaAgricultor entrega = EntregaAgricultor.builder().build();

        assertThat(entrega.calcularTotalKg()).isEqualByComparingTo("0.000");
        assertThat(entrega.calcularValorTotal()).isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("subtotal monetario usa HALF_UP na segunda casa decimal")
    void subtotalArredondaHalfUp() {
        ItemEntregaAgricultor item = item(
                produto("Macaxeira", new BigDecimal("5.00")), "0.001", "5.00");

        assertThat(item.calcularSubtotal()).isEqualByComparingTo("0.01");
    }

    @Test
    @DisplayName("subtotal usa o preco decimal congelado e mantem escala monetaria")
    void subtotalDecimalUsaPrecoPraticado() {
        EntregaAgricultor entrega = entrega(
                item(produto("Macaxeira", new BigDecimal("1.10")), "3.000", "1.10"));

        assertThat(entrega.calcularValorTotal()).isEqualByComparingTo("3.30");
    }
}
