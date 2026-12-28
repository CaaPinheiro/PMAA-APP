package com.barcarena.integrapmaa.mapper;

import com.barcarena.integrapmaa.dto.FuncionarioRespostaDTO;
import com.barcarena.integrapmaa.model.Funcionario;
import org.springframework.stereotype.Component;

@Component
public class FuncionarioMapper {

    public FuncionarioRespostaDTO toRespostaDTO(Funcionario funcionario) {
        if (funcionario == null) {
            return null;
        }
        return new FuncionarioRespostaDTO(
                funcionario.getId(),
                funcionario.getNome(),
                funcionario.getCargo(),
                funcionario.getLogin(),
                funcionario.getPapel(),
                funcionario.isAtivo(),
                funcionario.isAdministrador());
    }
}
