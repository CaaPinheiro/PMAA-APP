package com.barcarena.integrapmaa.controller;

import com.barcarena.integrapmaa.dto.ConsultaEntregaAgricultorDTO;
import com.barcarena.integrapmaa.dto.PaginaEntregasAgricultorDTO;
import com.barcarena.integrapmaa.model.EntregaAgricultor;
import com.barcarena.integrapmaa.service.EntregaAgricultorService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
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
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") Integer page,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(defaultValue = "dataEntrega") String sort,
            @RequestParam(defaultValue = "DESC") String direction) {
        Page<EntregaAgricultor> pagina = service.buscarPaginado(
                agricultorId, dataInicial, dataFinal, q, page, size, sort, direction);
        return new PaginaEntregasAgricultorDTO(
                pagina.getContent().stream().map(ConsultaEntregaAgricultorDTO::de).toList(),
                pagina.getNumber(),
                pagina.getSize(),
                pagina.getTotalElements(),
                pagina.getTotalPages(),
                pagina.isFirst(),
                pagina.isLast());
    }

    @GetMapping("/{id}")
    public ConsultaEntregaAgricultorDTO buscar(@PathVariable Long id) {
        return ConsultaEntregaAgricultorDTO.de(service.buscarPorId(id));
    }

    @PostMapping
    public ResponseEntity<ConsultaEntregaAgricultorDTO> registrar(@RequestBody EntregaAgricultor entrega,
                                                                  Principal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ConsultaEntregaAgricultorDTO.de(service.registrar(entrega, principal.getName())));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable Long id) {
        service.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
