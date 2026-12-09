package com.barcarena.integrapmaa.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AgricultorAtualizacaoDTO(
        @NotBlank(message = "Nome e obrigatorio")
        String nome,

        @Email(message = "E-mail invalido")
        @Size(max = 120, message = "E-mail deve ter no maximo 120 caracteres")
        String email,

        @Size(max = 11, message = "Telefone deve ter no maximo 11 caracteres")
        String telefone,

        @NotBlank(message = "Numero da DAP e obrigatorio")
        String numeroDap,

        @NotNull(message = "Validade da DAP e obrigatoria")
        LocalDate validadeDap,

        EnderecoDTO endereco,

        Set<ProdutoReferenciaDTO> produtosFornecidos,

        List<Long> produtosRemovidos,

        String observacoes
) {}
