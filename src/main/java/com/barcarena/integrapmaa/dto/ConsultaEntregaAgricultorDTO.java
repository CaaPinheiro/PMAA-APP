package com.barcarena.integrapmaa.dto;

import java.time.LocalDate;
import java.util.List;

public record ConsultaEntregaAgricultorDTO(
        Long id,
        AgricultorConsultaDTO agricultor,
        FuncionarioResumoDTO registradoPor,
        LocalDate dataEntrega,
        List<ItemEntregaAgricultorRespostaDTO> itens
) {}
