package com.barcarena.integrapmaa.dto;

import com.barcarena.integrapmaa.model.enums.Papel;

public record FuncionarioRespostaDTO(
        Long id,
        String nome,
        String cargo,
        String login,
        Papel papel,
        boolean ativo,
        boolean administrador
) {}
