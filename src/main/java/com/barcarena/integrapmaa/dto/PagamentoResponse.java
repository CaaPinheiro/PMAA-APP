package com.barcarena.integrapmaa.dto;

import com.barcarena.integrapmaa.model.ItemPagamento;
import com.barcarena.integrapmaa.model.Pagamento;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Resposta da autorização com dados operacionais e itens financeiros históricos. */
public record PagamentoResponse(
        Long id,
        AgricultorReferencia agricultor,
        FuncionarioReferencia autorizadoPor,
        int mesReferencia,
        int anoReferencia,
        BigDecimal valorTotal,
        BigDecimal quantidadeTotalKg,
        int totalEntregas,
        LocalDate dataPagamento,
        List<ItemResposta> itens
) {
    public static PagamentoResponse de(Pagamento pagamento) {
        return new PagamentoResponse(
                pagamento.getId(),
                new AgricultorReferencia(pagamento.getAgricultor().getId(),
                        pagamento.getAgricultor().getNome(), pagamento.getAgricultor().getCpf(),
                        pagamento.getAgricultor().getNumeroDap()),
                new FuncionarioReferencia(pagamento.getAutorizadoPor().getId(),
                        pagamento.getAutorizadoPor().getNome()),
                pagamento.getMesReferencia(),
                pagamento.getAnoReferencia(),
                pagamento.getValorTotal(),
                pagamento.getQuantidadeTotalKg(),
                pagamento.getTotalEntregas(),
                pagamento.getDataPagamento(),
                pagamento.getItens().stream().map(ItemResposta::de).toList());
    }

    public record AgricultorReferencia(Long id, String nome, String cpf, String numeroDap) {}

    public record FuncionarioReferencia(Long id, String nome) {}

    public record ItemResposta(
            Long id,
            Long produtoId,
            String produto,
            BigDecimal quantidadeKg,
            BigDecimal precoUnitario,
            BigDecimal subtotal
    ) {
        private static ItemResposta de(ItemPagamento item) {
            return new ItemResposta(item.getId(), item.getProdutoId(), item.getNomeProduto(),
                    item.getQuantidadeKg(), item.getPrecoUnitario(), item.getSubtotal());
        }
    }
}
