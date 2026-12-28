package com.barcarena.integrapmaa.controller;

import com.barcarena.integrapmaa.dto.EntregaCestaCriacaoDTO;
import com.barcarena.integrapmaa.dto.EntregaCestaDetalheDTO;
import com.barcarena.integrapmaa.dto.PaginaEntregaCestaDTO;
import com.barcarena.integrapmaa.security.FuncionarioAutenticado;
import com.barcarena.integrapmaa.service.EntregaCestaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** RF04 - Entrega de cestas as entidades beneficiarias. */
@RestController
@RequestMapping("/api/entregas-cesta")
@RequiredArgsConstructor
public class EntregaCestaController {

    private final EntregaCestaService service;

    @GetMapping
    public PaginaEntregaCestaDTO listar(
            @RequestParam(required = false) Long beneficiarioId,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        return service.listar(beneficiarioId, q, page, size);
    }

    @GetMapping("/{id}")
    public EntregaCestaDetalheDTO buscar(@PathVariable Long id) {
        return service.buscarPorIdDTO(id);
    }

    @PostMapping
    public ResponseEntity<EntregaCestaDetalheDTO> registrar(
            @Valid @RequestBody EntregaCestaCriacaoDTO dto,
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
