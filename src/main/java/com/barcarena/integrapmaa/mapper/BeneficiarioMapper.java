package com.barcarena.integrapmaa.mapper;

import com.barcarena.integrapmaa.dto.BeneficiarioRespostaDTO;
import com.barcarena.integrapmaa.dto.EnderecoDTO;
import com.barcarena.integrapmaa.model.Beneficiario;
import com.barcarena.integrapmaa.model.Endereco;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class BeneficiarioMapper {

    public BeneficiarioRespostaDTO toRespostaDTO(Beneficiario beneficiario) {
        if (beneficiario == null) {
            return null;
        }
        return new BeneficiarioRespostaDTO(
                beneficiario.getId(),
                beneficiario.getNome(),
                beneficiario.getResponsavel(),
                beneficiario.getEmail(),
                beneficiario.getTelefone(),
                toEnderecoDTO(beneficiario.getEndereco()),
                beneficiario.getPublicoAtendido() == null
                        ? List.of()
                        : List.copyOf(beneficiario.getPublicoAtendido()),
                beneficiario.getRefeicoesOfertadas() == null
                        ? List.of()
                        : List.copyOf(beneficiario.getRefeicoesOfertadas()),
                beneficiario.isAtivo());
    }

    private EnderecoDTO toEnderecoDTO(Endereco endereco) {
        if (endereco == null) {
            return null;
        }
        return new EnderecoDTO(
                endereco.getLogradouro(),
                endereco.getNumero(),
                endereco.getComplemento(),
                endereco.getBairroComunidade(),
                endereco.getCidade(),
                endereco.getUf(),
                endereco.getCep());
    }

    public Endereco toEndereco(EnderecoDTO endereco) {
        if (endereco == null) {
            return null;
        }
        return Endereco.builder()
                .logradouro(endereco.logradouro())
                .numero(endereco.numero())
                .complemento(endereco.complemento())
                .bairroComunidade(endereco.bairroComunidade())
                .cidade(endereco.cidade())
                .uf(endereco.uf())
                .cep(endereco.cep())
                .build();
    }
}
