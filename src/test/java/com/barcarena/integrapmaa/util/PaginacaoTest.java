package com.barcarena.integrapmaa.util;

import com.barcarena.integrapmaa.exception.RegraNegocioException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaginacaoTest {

    @Test
    @DisplayName("aplica valores padrao quando page e size sao nulos")
    void aplicaValoresPadrao() {
        Paginacao.Parametros parametros = Paginacao.validar(null, null);

        assertThat(parametros.pagina()).isZero();
        assertThat(parametros.tamanho()).isEqualTo(Paginacao.TAMANHO_PADRAO);
        assertThat(Paginacao.TAMANHO_PADRAO).isEqualTo(10);
    }

    @Test
    @DisplayName("aceita os limites validos de pagina e tamanho")
    void aceitaLimitesValidos() {
        Paginacao.Parametros parametros = Paginacao.validar(0, Paginacao.TAMANHO_MAXIMO);

        assertThat(parametros.pagina()).isZero();
        assertThat(parametros.tamanho()).isEqualTo(100);
    }

    @Test
    @DisplayName("rejeita page negativo com a mensagem existente")
    void rejeitaPaginaNegativa() {
        assertThatThrownBy(() -> Paginacao.validar(-1, 10))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Parametro page nao pode ser negativo");
    }

    @Test
    @DisplayName("rejeita size zero ou negativo com a mensagem existente")
    void rejeitaTamanhoNaoPositivo() {
        assertThatThrownBy(() -> Paginacao.validar(0, 0))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Parametro size deve ser maior que zero");
        assertThatThrownBy(() -> Paginacao.validar(0, -1))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Parametro size deve ser maior que zero");
    }

    @Test
    @DisplayName("rejeita size acima do limite com a mensagem existente")
    void rejeitaTamanhoAcimaDoLimite() {
        assertThatThrownBy(() -> Paginacao.validar(0, Paginacao.TAMANHO_MAXIMO + 1))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Parametro size nao pode ultrapassar 100");
    }
}
