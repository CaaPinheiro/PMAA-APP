package com.barcarena.integrapmaa.dto;

import com.barcarena.integrapmaa.model.enums.FaixaEtaria;
import com.barcarena.integrapmaa.model.enums.TipoRefeicao;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

import java.util.Set;

/** Contrato de entrada para edicao de beneficiario (RF02). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record BeneficiarioAtualizacaoDTO(
        @NotBlank(message = "Nome da entidade e obrigatorio")
        String nome,

        @NotBlank(message = "Responsavel e obrigatorio")
        String responsavel,

        String email,

        String telefone,

        @Valid
        EnderecoDTO endereco,

        Set<FaixaEtaria> publicoAtendido,

        Set<TipoRefeicao> refeicoesOfertadas
) {}
