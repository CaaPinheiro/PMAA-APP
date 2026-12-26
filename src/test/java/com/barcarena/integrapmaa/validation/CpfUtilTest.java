package com.barcarena.integrapmaa.validation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class CpfUtilTest {

    @ParameterizedTest
    @CsvSource({
            "68048645224,68048645224",
            "'680.486.452-24',68048645224",
            "'000.123.456-78',00012345678",
            "'754.409.772-34',75440977234",
            "' 680 486 452 24 ',68048645224",
            "'CPF: 680.486.452-24',68048645224"
    })
    @DisplayName("remove caracteres nao numericos e preserva zeros a esquerda")
    void normalizaRemovendoNaoNumericos(String entrada, String esperado) {
        assertThat(CpfUtil.normalizar(entrada)).isEqualTo(esperado);
        assertThat(CpfUtil.valido(entrada)).isTrue();
    }

    @Test
    @DisplayName("entrada nula resulta em string vazia")
    void normalizaNuloParaVazio() {
        assertThat(CpfUtil.normalizar(null)).isEmpty();
        assertThat(CpfUtil.valido(null)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"1234567890", "123456789012", "", "   ", "abc.def.ghi-jk"})
    @DisplayName("rejeita CPF que nao resulta em 11 digitos")
    void rejeitaForaDoTamanho(String entrada) {
        assertThat(CpfUtil.valido(entrada)).isFalse();
    }
}
