package com.barcarena.integrapmaa.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ProdutoReferenciaDTO(Long id) {}
