package com.barcarena.integrapmaa.validation;

public final class CpfUtil {

    public static final int TAMANHO = 11;

    private CpfUtil() {
    }

    public static String normalizar(String cpf) {
        if (cpf == null) {
            return "";
        }
        return cpf.replaceAll("[^0-9]", "");
    }

    public static boolean valido(String cpf) {
        return normalizar(cpf).length() == TAMANHO;
    }
}
