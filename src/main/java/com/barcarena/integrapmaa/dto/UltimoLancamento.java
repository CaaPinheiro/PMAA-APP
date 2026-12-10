package com.barcarena.integrapmaa.dto;

import java.time.LocalDate;

public record UltimoLancamento(
        Long id,
        String nome,
        double kg,
        LocalDate data
) {}
