package com.barcarena.integrapmaa.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TextoNormalizadorTest {

    @Test
    void ignoraCaixaEEspacos() {
        assertThat(TextoNormalizador.normalizar("Cebola"))
                .isEqualTo(TextoNormalizador.normalizar("cebola"));
        assertThat(TextoNormalizador.normalizar("CEBOLA"))
                .isEqualTo(TextoNormalizador.normalizar("Cebola"));
        assertThat(TextoNormalizador.normalizar(" Cebola ")).isEqualTo("cebola");
        assertThat(TextoNormalizador.normalizar("Cebola   branca"))
                .isEqualTo(TextoNormalizador.normalizar("  Cebola  branca  "));
    }

    @Test
    void removeDiacriticos() {
        assertThat(TextoNormalizador.normalizar("Pimentão")).isEqualTo("pimentao");
        assertThat(TextoNormalizador.normalizar("Pimentao")).isEqualTo("pimentao");
        assertThat(TextoNormalizador.normalizar("Abóbora")).isEqualTo("abobora");
        assertThat(TextoNormalizador.normalizar("Açúcar")).isEqualTo("acucar");
        assertThat(TextoNormalizador.normalizar("Maçã")).isEqualTo("maca");
    }

    @Test
    void preservaDiferencasRelevantes() {
        assertThat(TextoNormalizador.normalizar("Cebola branca"))
                .isNotEqualTo(TextoNormalizador.normalizar("Cebola roxa"));
        assertThat(TextoNormalizador.normalizar("Tomate"))
                .isNotEqualTo(TextoNormalizador.normalizar("Tomate cereja"));
    }

    @Test
    void nuloViraStringVazia() {
        assertThat(TextoNormalizador.normalizar(null)).isEmpty();
        assertThat(TextoNormalizador.normalizarBusca(null)).isNull();
        assertThat(TextoNormalizador.normalizarBusca("   ")).isNull();
        assertThat(TextoNormalizador.normalizarBusca(" Abóbora ")).isEqualTo("abobora");
    }
}
