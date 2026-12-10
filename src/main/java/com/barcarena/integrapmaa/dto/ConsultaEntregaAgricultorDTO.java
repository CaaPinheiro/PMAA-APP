package com.barcarena.integrapmaa.dto;

import com.barcarena.integrapmaa.model.Agricultor;
import com.barcarena.integrapmaa.model.EntregaAgricultor;
import com.barcarena.integrapmaa.model.Funcionario;
import com.barcarena.integrapmaa.model.ItemEntregaAgricultor;

import java.time.LocalDate;
import java.util.List;


public record ConsultaEntregaAgricultorDTO(
        Long id,
        Agricultor agricultor,
        FuncionarioResumoDTO registradoPor,
        LocalDate dataEntrega,
        List<ItemEntregaAgricultor> itens
) {

    public static ConsultaEntregaAgricultorDTO de(EntregaAgricultor entrega) {
        return new ConsultaEntregaAgricultorDTO(
                entrega.getId(),
                entrega.getAgricultor(),
                resumo(entrega.getRegistradoPor()),
                entrega.getDataEntrega(),
                entrega.getItens());
    }

    private static FuncionarioResumoDTO resumo(Funcionario funcionario) {
        if (funcionario == null) {
            return null;
        }
        return new FuncionarioResumoDTO(
                funcionario.getId(), funcionario.getNome(), funcionario.getCargo());
    }
}
