package com.barcarena.integrapmaa.dto;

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
        Double quantidadeRecebidaKgMes,
        Double valorRecebidoMes,
        Double quantidadeDistribuidaKgMes,
        Long agricultoresParticipantes,
        Long beneficiariosAtendidos,
        List<UltimoLancamento> ultimosRecebidos,
        List<UltimoLancamento> ultimosEntregues,
        List<String> informacoesIndisponiveis
) {}
