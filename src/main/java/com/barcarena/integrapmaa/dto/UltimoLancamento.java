package com.barcarena.integrapmaa.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record UltimoLancamento(
        Long id,
        String nome,
        BigDecimal kg,
        LocalDate data
) {}
