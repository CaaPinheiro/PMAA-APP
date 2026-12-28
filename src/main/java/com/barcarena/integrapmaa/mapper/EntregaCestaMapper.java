package com.barcarena.integrapmaa.mapper;

import com.barcarena.integrapmaa.dto.EntregaCestaDetalheDTO;
import com.barcarena.integrapmaa.dto.EntregaCestaDetalheDTO.BeneficiarioDetalhe;
import com.barcarena.integrapmaa.dto.EntregaCestaDetalheDTO.ItemResposta;
import com.barcarena.integrapmaa.dto.EntregaCestaDetalheDTO.ProdutoDetalhe;
import com.barcarena.integrapmaa.dto.FuncionarioResumoDTO;
import com.barcarena.integrapmaa.model.Beneficiario;
import com.barcarena.integrapmaa.model.EntregaCesta;
import com.barcarena.integrapmaa.model.Funcionario;
import com.barcarena.integrapmaa.model.ItemEntregaCesta;
import com.barcarena.integrapmaa.model.Produto;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class EntregaCestaMapper {

    public EntregaCestaDetalheDTO toDetalheDTO(EntregaCesta entrega) {
        if (entrega == null) {
            return null;
        }
        return new EntregaCestaDetalheDTO(
                entrega.getId(),
                toBeneficiarioDetalhe(entrega.getBeneficiario()),
                toFuncionarioResumo(entrega.getRegistradoPor()),
                entrega.getDataEntrega(),
                entrega.getQuantidadeCestas(),
                entrega.getItens() == null
                        ? List.of()
                        : entrega.getItens().stream().map(this::toItemResposta).toList());
    }

    private BeneficiarioDetalhe toBeneficiarioDetalhe(Beneficiario beneficiario) {
        if (beneficiario == null) {
            return null;
        }
        return new BeneficiarioDetalhe(
                beneficiario.getId(),
                beneficiario.getNome(),
                beneficiario.getResponsavel(),
                beneficiario.isAtivo());
    }

    private FuncionarioResumoDTO toFuncionarioResumo(Funcionario funcionario) {
        if (funcionario == null) {
            return null;
        }
        return new FuncionarioResumoDTO(
                funcionario.getId(),
                funcionario.getNome(),
                funcionario.getCargo());
    }

    private ItemResposta toItemResposta(ItemEntregaCesta item) {
        if (item == null) {
            return null;
        }
        return new ItemResposta(
                item.getId(),
                toProdutoDetalhe(item.getProduto()),
                item.getQuantidadeKg());
    }

    private ProdutoDetalhe toProdutoDetalhe(Produto produto) {
        if (produto == null) {
            return null;
        }
        return new ProdutoDetalhe(
                produto.getId(),
                produto.getNome(),
                produto.isAtivo());
    }
}
