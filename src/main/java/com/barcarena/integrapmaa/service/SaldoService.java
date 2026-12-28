package com.barcarena.integrapmaa.service;

import com.barcarena.integrapmaa.dto.ItemSaldo;
import com.barcarena.integrapmaa.dto.SaldoMensal;
import com.barcarena.integrapmaa.exception.RegraNegocioException;
import com.barcarena.integrapmaa.model.Agricultor;
import com.barcarena.integrapmaa.model.EntregaAgricultor;
import com.barcarena.integrapmaa.model.ItemEntregaAgricultor;
import com.barcarena.integrapmaa.model.Pagamento;
import com.barcarena.integrapmaa.repository.EntregaAgricultorRepository;
import com.barcarena.integrapmaa.repository.PagamentoRepository;
import com.barcarena.integrapmaa.util.PrecisaoDecimal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.math.BigDecimal;

/**
 * RF05 - Saldo dos produtos vendidos.
 *
 * Consolida as entregas de um agricultor no mes discriminando, por item,
 * a quantidade entregue, o preco praticado e o valor a receber, alem do
 * valor total final.
 *
 * O agrupamento considera produto E preco praticado: se o preco de um
 * produto mudou no meio do mes, cada faixa aparece em uma linha propria,
 * de modo que o comprovante reflita exatamente o que foi acordado em
 * cada entrega.
 */
@Service
@RequiredArgsConstructor
public class SaldoService {

    private final EntregaAgricultorRepository entregaRepository;
    private final PagamentoRepository pagamentoRepository;
    private final AgricultorService agricultorService;

    public SaldoMensal calcular(Long agricultorId, int mes, int ano) {
        validarPeriodo(mes, ano);
        Agricultor agricultor = agricultorService.buscarPorId(agricultorId);
        List<EntregaAgricultor> entregas =
                entregaRepository.buscarPorAgricultorNoPeriodo(agricultorId, mes, ano);
        Pagamento pagamento = pagamentoRepository
                .findByAgricultorIdAndMesReferenciaAndAnoReferencia(agricultorId, mes, ano)
                .orElse(null);
        return montar(agricultor, mes, ano, entregas, pagamento);
    }

    /** Saldo de todos os agricultores que entregaram no periodo. */
    public List<SaldoMensal> calcularTodos(int mes, int ano) {
        validarPeriodo(mes, ano);

        Map<Long, Pagamento> pagamentosPorAgricultor = pagamentoRepository
                .findByAnoReferenciaAndMesReferencia(ano, mes).stream()
                .collect(Collectors.toMap(
                        pagamento -> pagamento.getAgricultor().getId(),
                        Function.identity(),
                        (primeiro, duplicado) -> primeiro));

        Map<Long, List<EntregaAgricultor>> porAgricultor = new LinkedHashMap<>();
        for (EntregaAgricultor entrega : entregaRepository.buscarPorPeriodoComItens(mes, ano)) {
            porAgricultor.computeIfAbsent(entrega.getAgricultor().getId(), k -> new ArrayList<>())
                         .add(entrega);
        }

        List<SaldoMensal> saldos = new ArrayList<>();
        porAgricultor.forEach((id, entregas) ->
                saldos.add(montar(entregas.get(0).getAgricultor(), mes, ano, entregas,
                        pagamentosPorAgricultor.get(id))));

        saldos.sort(Comparator.comparing(SaldoMensal::agricultorNome, String.CASE_INSENSITIVE_ORDER));
        return saldos;
    }

    private SaldoMensal montar(Agricultor agricultor, int mes, int ano,
                               List<EntregaAgricultor> entregas, Pagamento pagamento) {

        Map<ChaveAgrupamento, BigDecimal> quantidades = new LinkedHashMap<>();
        Map<ChaveAgrupamento, BigDecimal> subtotais = new LinkedHashMap<>();
        Map<ChaveAgrupamento, String> nomesProdutos = new LinkedHashMap<>();
        Map<ChaveAgrupamento, BigDecimal> precosPraticados = new LinkedHashMap<>();

        for (EntregaAgricultor entrega : entregas) {
            for (ItemEntregaAgricultor item : entrega.getItens()) {
                String nomeProduto = item.getProduto() != null
                        ? item.getProduto().getNome() : "Produto removido";
                BigDecimal preco = item.getPrecoPraticado().setScale(PrecisaoDecimal.ESCALA_PRECO);
                ChaveAgrupamento chave = new ChaveAgrupamento(
                        item.getProduto() == null ? null : item.getProduto().getId(), preco);

                quantidades.merge(chave, item.getQuantidadeKg(), BigDecimal::add);
                BigDecimal subtotal = item.getQuantidadeKg().multiply(preco).setScale(
                        PrecisaoDecimal.ESCALA_MONETARIA,
                        PrecisaoDecimal.ARREDONDAMENTO_MONETARIO);
                subtotais.merge(chave, subtotal, BigDecimal::add);
                nomesProdutos.putIfAbsent(chave, nomeProduto);
                precosPraticados.putIfAbsent(chave, preco);
            }
        }

        List<ItemSaldo> itens = new ArrayList<>();
        quantidades.forEach((chave, quantidadeBruta) -> {
            BigDecimal quantidade = quantidadeBruta.setScale(
                    PrecisaoDecimal.ESCALA_QUANTIDADE,
                    PrecisaoDecimal.ARREDONDAMENTO_QUANTIDADE);
            BigDecimal preco = precosPraticados.get(chave);
            BigDecimal subtotal = subtotais.get(chave).setScale(PrecisaoDecimal.ESCALA_MONETARIA);
            itens.add(new ItemSaldo(chave.produtoId(), nomesProdutos.get(chave), quantidade, preco, subtotal));
        });
        BigDecimal quantidadeTotal = itens.stream()
                .map(ItemSaldo::quantidadeKg)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(PrecisaoDecimal.ESCALA_QUANTIDADE);
        BigDecimal valorTotal = itens.stream()
                .map(ItemSaldo::subtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(PrecisaoDecimal.ESCALA_MONETARIA);

        return new SaldoMensal(
                agricultor.getId(),
                agricultor.getNome(),
                agricultor.getCpf(),
                agricultor.getNumeroDap(),
                mes, ano,
                entregas.size(),
                itens,
                quantidadeTotal,
                valorTotal,
                pagamento != null,
                pagamento == null ? null : pagamento.getDataPagamento()
        );
    }

    private record ChaveAgrupamento(Long produtoId, BigDecimal preco) {}

    private void validarPeriodo(int mes, int ano) {
        if (mes < 1 || mes > 12) {
            throw new RegraNegocioException("Mes invalido: " + mes);
        }
        if (ano < 2000 || ano > 2100) {
            throw new RegraNegocioException("Ano invalido: " + ano);
        }
    }
}
