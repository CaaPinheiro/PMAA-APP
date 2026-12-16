package com.barcarena.integrapmaa.mapper;

import com.barcarena.integrapmaa.dto.ConsultaEntregaAgricultorDTO;
import com.barcarena.integrapmaa.dto.FuncionarioResumoDTO;
import com.barcarena.integrapmaa.dto.ItemEntregaAgricultorRespostaDTO;
import com.barcarena.integrapmaa.model.EntregaAgricultor;
import com.barcarena.integrapmaa.model.Funcionario;
import org.springframework.stereotype.Component;

@Component
public class EntregaAgricultorMapper {

    private final AgricultorMapper agricultorMapper;
    private final ProdutoMapper produtoMapper;

    public EntregaAgricultorMapper(AgricultorMapper agricultorMapper, ProdutoMapper produtoMapper) {
        this.agricultorMapper = agricultorMapper;
        this.produtoMapper = produtoMapper;
    }

    public ConsultaEntregaAgricultorDTO toConsultaDTO(EntregaAgricultor entrega) {
        return new ConsultaEntregaAgricultorDTO(
                entrega.getId(),
                agricultorMapper.toAgricultorDTO(entrega.getAgricultor()),
                toFuncionarioResumoDTO(entrega.getRegistradoPor()),
                entrega.getDataEntrega(),
                entrega.getItens().stream()
                        .map(item -> new ItemEntregaAgricultorRespostaDTO(
                                item.getId(),
                                produtoMapper.toProdutoRespostaDTO(item.getProduto()),
                                item.getQuantidadeKg(),
                                item.getPrecoPraticado()))
                        .toList());
    }

    private FuncionarioResumoDTO toFuncionarioResumoDTO(Funcionario funcionario) {
        if (funcionario == null) {
            return null;
        }
        return new FuncionarioResumoDTO(
                funcionario.getId(),
                funcionario.getNome(),
                funcionario.getCargo());
    }
}
