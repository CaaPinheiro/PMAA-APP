package com.barcarena.integrapmaa.util;

import com.barcarena.integrapmaa.exception.RegraNegocioException;

/**
 * Validacao comum dos parametros de paginacao (pagina e tamanho) usados pelas
 * consultas paginadas. Os critérios de ordenacao permanecem em cada servico.
 */
public final class Paginacao {

    public static final int TAMANHO_PADRAO = 10;
    public static final int TAMANHO_MAXIMO = 100;

    private Paginacao() {
    }

    public record Parametros(int pagina, int tamanho) {
    }

    public static Parametros validar(Integer page, Integer size) {
        int pagina = page == null ? 0 : page;
        int tamanho = size == null ? TAMANHO_PADRAO : size;
        if (pagina < 0) {
            throw new RegraNegocioException("Parametro page nao pode ser negativo");
        }
        if (tamanho <= 0) {
            throw new RegraNegocioException("Parametro size deve ser maior que zero");
        }
        if (tamanho > TAMANHO_MAXIMO) {
            throw new RegraNegocioException("Parametro size nao pode ultrapassar " + TAMANHO_MAXIMO);
        }
        return new Parametros(pagina, tamanho);
    }
}
