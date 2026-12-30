package com.barcarena.integrapmaa.controller;

import com.barcarena.integrapmaa.dto.ConsultaEntregaAgricultorDTO;
import com.barcarena.integrapmaa.dto.EntregaAgricultorCriacaoDTO;
import com.barcarena.integrapmaa.dto.PaginaEntregasAgricultorDTO;
import com.barcarena.integrapmaa.security.FuncionarioAutenticado;
import com.barcarena.integrapmaa.service.EntregaAgricultorService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

/** RF06 - Recebimento de produtos dos agricultores. */
@RestController
@RequestMapping("/api/entregas-agricultor")
@RequiredArgsConstructor
public class EntregaAgricultorController {

    private final EntregaAgricultorService service;

    @GetMapping
    public PaginaEntregasAgricultorDTO listar(
            @RequestParam(required = false) Long agricultorId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicial,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFinal,
            @RequestParam(required = false) Integer mes,
            @RequestParam(required = false) Integer ano,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") Integer page,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(defaultValue = "dataEntrega") String sort,
            @RequestParam(defaultValue = "DESC") String direction) {
        return service.listarDTO(
                agricultorId, dataInicial, dataFinal, mes, ano, q, page, size, sort, direction);
    }

    @GetMapping("/{id}")
    public ConsultaEntregaAgricultorDTO buscar(@PathVariable Long id) {
        return service.buscarPorIdDTO(id);
    }

    @PostMapping
    public ResponseEntity<ConsultaEntregaAgricultorDTO> registrar(
            @Valid @RequestBody EntregaAgricultorCriacaoDTO dto,
            @AuthenticationPrincipal FuncionarioAutenticado funcionario) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.registrarDTO(dto, funcionario.login()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable Long id) {
        service.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
