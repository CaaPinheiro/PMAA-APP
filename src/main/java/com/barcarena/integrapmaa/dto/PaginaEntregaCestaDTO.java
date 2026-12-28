package com.barcarena.integrapmaa.dto;

import java.util.List;

public record PaginaEntregaCestaDTO(
        List<EntregaCestaResumoDTO> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {}
