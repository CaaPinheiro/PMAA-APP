package com.barcarena.integrapmaa.dto;

import com.barcarena.integrapmaa.model.enums.FaixaEtaria;
import com.barcarena.integrapmaa.model.enums.TipoRefeicao;

import java.util.List;

public record BeneficiarioRespostaDTO(
        Long id,
        String nome,
        String responsavel,
        String email,
        String telefone,
        EnderecoDTO endereco,
        List<FaixaEtaria> publicoAtendido,
        List<TipoRefeicao> refeicoesOfertadas,
        boolean ativo
) {}
