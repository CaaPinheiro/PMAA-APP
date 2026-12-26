package com.barcarena.integrapmaa.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record EnderecoDTO(
        String logradouro,
        String numero,
        String complemento,
        String bairroComunidade,
        String cidade,
        String uf,
        String cep
) {}
