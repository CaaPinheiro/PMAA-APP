package com.barcarena.integrapmaa.util;

import java.math.RoundingMode;

public final class PrecisaoDecimal {

    public static final int ESCALA_QUANTIDADE = 3;
    public static final int ESCALA_PRECO = 2;
    public static final int ESCALA_MONETARIA = 2;
    public static final RoundingMode ARREDONDAMENTO_QUANTIDADE = RoundingMode.HALF_UP;
    public static final RoundingMode ARREDONDAMENTO_MONETARIO = RoundingMode.HALF_UP;

    private PrecisaoDecimal() {}
}
