package com.barcarena.integrapmaa.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Contrato de saida do agricultor.
 */
public record AgricultorConsultaDTO(
        Long id,
        String nome,
        String cpf,
        String email,
        String telefone,
        String numeroDap,
        LocalDate validadeDap,
        boolean dapVencida,
        EnderecoDTO endereco,
        List<ProdutoRespostaDTO> produtosFornecidos,
        String observacoes,
        boolean ativo
) {}
