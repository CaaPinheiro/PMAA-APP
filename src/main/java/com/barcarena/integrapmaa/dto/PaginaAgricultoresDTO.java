package com.barcarena.integrapmaa.dto;

import java.util.List;

public record PaginaAgricultoresDTO(
        List<AgricultorConsultaDTO> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {}
