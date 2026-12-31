package com.barcarena.integrapmaa.util;

import java.text.Normalizer;
import java.util.Locale;


public final class TextoNormalizador {

    private TextoNormalizador() {
    }

    public static String normalizar(String texto) {
        if (texto == null) {
            return "";
        }
        String semEspacosExcedentes = texto.trim().replaceAll("\\s+", " ");
        String minusculo = semEspacosExcedentes.toLowerCase(Locale.ROOT);
        return Normalizer.normalize(minusculo, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
    }

    public static String normalizarBusca(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        return normalizar(texto);
    }
}
