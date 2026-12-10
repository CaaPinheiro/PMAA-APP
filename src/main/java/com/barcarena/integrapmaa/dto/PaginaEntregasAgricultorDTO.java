package com.barcarena.integrapmaa.dto;

import java.util.List;


public record PaginaEntregasAgricultorDTO(
        List<ConsultaEntregaAgricultorDTO> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {}
