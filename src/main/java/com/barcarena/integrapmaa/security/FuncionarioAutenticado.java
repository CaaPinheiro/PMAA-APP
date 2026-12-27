package com.barcarena.integrapmaa.security;

import com.barcarena.integrapmaa.model.enums.Papel;

import java.security.Principal;

/** Identidade e dados atuais carregados pelo filtro para esta requisição. */
public record FuncionarioAutenticado(
        Long id,
        String login,
        String nome,
        String cargo,
        Papel papel,
        long versaoSessao) implements Principal {

    @Override
    public String getName() {
        return login;
    }
}
