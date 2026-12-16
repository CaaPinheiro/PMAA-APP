package com.barcarena.integrapmaa.service;

import com.barcarena.integrapmaa.dto.*;
import com.barcarena.integrapmaa.exception.RegraNegocioException;
import com.barcarena.integrapmaa.model.EntregaCesta;
import com.barcarena.integrapmaa.model.ItemEntregaCesta;
import com.barcarena.integrapmaa.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.*;

/**
 * RF08 - Geracao de relatorios mensais.
 * Produz os dados consolidados; a exportacao em PDF e a impressao sao
 * feitas pelo navegador a partir da versao formatada do relatorio.
 */
@Service
@RequiredArgsConstructor
public class RelatorioService {

    private static final int LIMITE_ULTIMOS_LANCAMENTOS = 5;

    private final SaldoService saldoService;
    private final EntregaCestaRepository entregaCestaRepository;
    private final EntregaAgricultorRepository entregaAgricultorRepository;
    private final AgricultorRepository agricultorRepository;
    private final BeneficiarioRepository beneficiarioRepository;
    private final ProdutoRepository produtoRepository;

    /** Relatorio das entregas recebidas dos agricultores no mes. */
    public RelatorioEntregasAgricultores entregasAgricultores(int mes, int ano) {
        List<SaldoMensal> saldos = saldoService.calcularTodos(mes, ano);

        Map<String, double[]> acumulado = new LinkedHashMap<>(); // produto -> [qtd, valor]
        int totalEntregas = 0;

        for (SaldoMensal saldo : saldos) {
            totalEntregas += saldo.totalEntregas();
            for (ItemSaldo item : saldo.itens()) {
                double[] atual = acumulado.computeIfAbsent(item.produto(), k -> new double[2]);
                atual[0] += item.quantidadeKg();
                atual[1] += item.subtotal();
            }
        }

        List<ItemSaldo> totaisPorProduto = new ArrayList<>();
        acumulado.forEach((produto, valores) -> {
            double quantidade = SaldoService.arredondar(valores[0]);
            double valor = SaldoService.arredondar(valores[1]);
            // Preco medio ponderado do produto no periodo
            double precoMedio = quantidade > 0 ? SaldoService.arredondar(valor / quantidade) : 0;
            totaisPorProduto.add(new ItemSaldo(produto, quantidade, precoMedio, valor));
        });
        totaisPorProduto.sort(Comparator.comparing(ItemSaldo::produto, String.CASE_INSENSITIVE_ORDER));

        double quantidadeTotal = saldos.stream().mapToDouble(SaldoMensal::quantidadeTotalKg).sum();
        double valorTotal = saldos.stream().mapToDouble(SaldoMensal::valorTotal).sum();

        return new RelatorioEntregasAgricultores(
                mes, ano, saldos, totaisPorProduto,
                saldos.size(), totalEntregas,
                SaldoService.arredondar(quantidadeTotal),
                SaldoService.arredondar(valorTotal));
    }

    /** Relatorio da distribuicao de cestas as entidades no mes. */
    public RelatorioDistribuicaoCestas distribuicaoCestas(int mes, int ano) {
        List<EntregaCesta> entregas = entregaCestaRepository.buscarPorPeriodo(mes, ano);

        Map<Long, List<EntregaCesta>> porBeneficiario = new LinkedHashMap<>();
        for (EntregaCesta entrega : entregas) {
            porBeneficiario.computeIfAbsent(entrega.getBeneficiario().getId(), k -> new ArrayList<>())
                           .add(entrega);
        }

        List<DistribuicaoBeneficiario> linhas = new ArrayList<>();
        Map<String, Double> totalGeralProdutos = new LinkedHashMap<>();
        int totalCestas = 0;

        for (List<EntregaCesta> doBeneficiario : porBeneficiario.values()) {
            Map<String, Double> porProduto = new LinkedHashMap<>();
            int cestas = 0;

            for (EntregaCesta entrega : doBeneficiario) {
                cestas += entrega.getQuantidadeCestas();
                for (ItemEntregaCesta item : entrega.getItens()) {
                    String nome = item.getProduto() != null
                            ? item.getProduto().getNome() : "Produto removido";
                    porProduto.merge(nome, item.getQuantidadeKg(), Double::sum);
                    totalGeralProdutos.merge(nome, item.getQuantidadeKg(), Double::sum);
                }
            }
            totalCestas += cestas;

            List<DistribuicaoBeneficiario.ItemDistribuicao> itens = new ArrayList<>();
            porProduto.forEach((produto, quantidade) -> itens.add(
                    new DistribuicaoBeneficiario.ItemDistribuicao(
                            produto, SaldoService.arredondar(quantidade))));
            itens.sort(Comparator.comparing(
                    DistribuicaoBeneficiario.ItemDistribuicao::produto, String.CASE_INSENSITIVE_ORDER));

            double quantidadeTotal = itens.stream()
                    .mapToDouble(DistribuicaoBeneficiario.ItemDistribuicao::quantidadeKg).sum();

            var beneficiario = doBeneficiario.get(0).getBeneficiario();
            linhas.add(new DistribuicaoBeneficiario(
                    beneficiario.getId(),
                    beneficiario.getNome(),
                    beneficiario.getResponsavel(),
                    doBeneficiario.size(),
                    cestas,
                    itens,
                    SaldoService.arredondar(quantidadeTotal)));
        }

        linhas.sort(Comparator.comparing(
                DistribuicaoBeneficiario::beneficiarioNome, String.CASE_INSENSITIVE_ORDER));

        List<DistribuicaoBeneficiario.ItemDistribuicao> totaisPorProduto = new ArrayList<>();
        totalGeralProdutos.forEach((produto, quantidade) -> totaisPorProduto.add(
                new DistribuicaoBeneficiario.ItemDistribuicao(
                        produto, SaldoService.arredondar(quantidade))));
        totaisPorProduto.sort(Comparator.comparing(
                DistribuicaoBeneficiario.ItemDistribuicao::produto, String.CASE_INSENSITIVE_ORDER));

        double quantidadeTotal = totaisPorProduto.stream()
                .mapToDouble(DistribuicaoBeneficiario.ItemDistribuicao::quantidadeKg).sum();

        return new RelatorioDistribuicaoCestas(
                mes, ano, linhas, totaisPorProduto,
                linhas.size(), entregas.size(), totalCestas,
                SaldoService.arredondar(quantidadeTotal));
    }

    /**
     * Indicadores da tela inicial.
     */
    public ResumoDashboard resumo(Integer mesParam, Integer anoParam) {
        Periodo periodo = resolverPeriodo(mesParam, anoParam);
        int mes = periodo.mes();
        int ano = periodo.ano();

        List<SaldoMensal> saldos = saldoService.calcularTodos(mes, ano);
        RelatorioDistribuicaoCestas distribuicao = distribuicaoCestas(mes, ano);

        double kgRecebido = SaldoService.arredondar(
                saldos.stream().mapToDouble(SaldoMensal::quantidadeTotalKg).sum());
        double valorRecebido = SaldoService.arredondar(
                saldos.stream().mapToDouble(SaldoMensal::valorTotal).sum());
        int totalRecebimentos = saldos.stream().mapToInt(SaldoMensal::totalEntregas).sum();

        long dapsVencidas = agricultorRepository.findByAtivoTrueOrderByNome().stream()
                .filter(a -> a.isDapVencida()).count();

        return new ResumoDashboard(
                mes, ano,
                agricultorRepository.countByAtivoTrue(),
                beneficiarioRepository.countByAtivoTrue(),
                produtoRepository.countByAtivoTrue(),
                dapsVencidas,
                totalRecebimentos,
                distribuicao.totalEntregas(),
                kgRecebido,
                valorRecebido,
                distribuicao.quantidadeTotalKg(),
                (long) saldos.size(),
                (long) distribuicao.totalBeneficiarios(),
                buscarUltimosRecebidos(mes, ano),
                buscarUltimosEntregues(mes, ano),
                List.of());
    }

    /**
     * Periodo efetivo do Dashboard. Sem parametros, prioriza o mes corrente
     * quando ha movimentacao; caso contrario usa o mes da movimentacao mais
     * recente entre recebimentos e entregas. Sem historico, usa o mes corrente.
     */
    private Periodo resolverPeriodo(Integer mesParam, Integer anoParam) {
        if ((mesParam == null) != (anoParam == null)) {
            throw new RegraNegocioException("Informe mes e ano juntos, ou nenhum dos dois");
        }
        if (mesParam != null) {
            validarPeriodo(mesParam, anoParam);
            return new Periodo(mesParam, anoParam);
        }

        LocalDate hoje = LocalDate.now();
        if (possuiMovimentacao(hoje.getMonthValue(), hoje.getYear())) {
            return new Periodo(hoje.getMonthValue(), hoje.getYear());
        }

        LocalDate ultimaMovimentacao = dataMaisRecenteComMovimentacao();
        if (ultimaMovimentacao == null) {
            return new Periodo(hoje.getMonthValue(), hoje.getYear());
        }
        return new Periodo(ultimaMovimentacao.getMonthValue(), ultimaMovimentacao.getYear());
    }

    private boolean possuiMovimentacao(int mes, int ano) {
        return entregaAgricultorRepository.existeMovimentacaoNoPeriodo(mes, ano)
                || entregaCestaRepository.existeMovimentacaoNoPeriodo(mes, ano);
    }

    private LocalDate dataMaisRecenteComMovimentacao() {
        LocalDate ultimoRecebimento = entregaAgricultorRepository.buscarDataMaisRecente();
        LocalDate ultimaEntrega = entregaCestaRepository.buscarDataMaisRecente();
        if (ultimoRecebimento == null) return ultimaEntrega;
        if (ultimaEntrega == null) return ultimoRecebimento;
        return ultimoRecebimento.isAfter(ultimaEntrega) ? ultimoRecebimento : ultimaEntrega;
    }

    private void validarPeriodo(int mes, int ano) {
        if (mes < 1 || mes > 12) {
            throw new RegraNegocioException("Mes invalido: " + mes);
        }
        if (ano < 2000 || ano > 2100) {
            throw new RegraNegocioException("Ano invalido: " + ano);
        }
    }

    private List<UltimoLancamento> buscarUltimosRecebidos(int mes, int ano) {
        Pageable limite = PageRequest.of(0, LIMITE_ULTIMOS_LANCAMENTOS);
        return entregaAgricultorRepository.buscarRecentesNoPeriodo(mes, ano, limite).stream()
                .map(entrega -> new UltimoLancamento(
                        entrega.getId(),
                        entrega.getAgricultor().getNome(),
                        SaldoService.arredondar(entrega.calcularTotalKg()),
                        entrega.getDataEntrega()))
                .toList();
    }

    private List<UltimoLancamento> buscarUltimosEntregues(int mes, int ano) {
        Pageable limite = PageRequest.of(0, LIMITE_ULTIMOS_LANCAMENTOS);
        return entregaCestaRepository.buscarRecentesNoPeriodo(mes, ano, limite).stream()
                .map(entrega -> new UltimoLancamento(
                        entrega.getId(),
                        entrega.getBeneficiario().getNome(),
                        SaldoService.arredondar(entrega.calcularTotalKg()),
                        entrega.getDataEntrega()))
                .toList();
    }

    private record Periodo(int mes, int ano) {}
}
