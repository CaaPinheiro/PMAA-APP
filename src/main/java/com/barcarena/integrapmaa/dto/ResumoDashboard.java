package com.barcarena.integrapmaa.dto;

import java.math.BigDecimal;
import java.util.List;

public record ResumoDashboard(
        int mes,
        int ano,
        Long agricultoresAtivos,
        Long beneficiariosAtivos,
        Long produtosAtivos,
        Long dapsVencidas,
        Integer entregasAgricultorMes,
        Integer entregasCestaMes,
        BigDecimal quantidadeRecebidaKgMes,
        BigDecimal valorRecebidoMes,
        BigDecimal quantidadeDistribuidaKgMes,
        Long agricultoresParticipantes,
        Long beneficiariosAtendidos,
        List<UltimoLancamento> ultimosRecebidos,
        List<UltimoLancamento> ultimosEntregues,
        List<String> informacoesIndisponiveis
) {}
