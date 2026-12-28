package com.barcarena.integrapmaa.controller;

import com.barcarena.integrapmaa.dto.AgricultorAtualizacaoDTO;
import com.barcarena.integrapmaa.dto.AgricultorCriacaoDTO;
import com.barcarena.integrapmaa.dto.AgricultorConsultaDTO;
import com.barcarena.integrapmaa.dto.PaginaAgricultoresDTO;
import com.barcarena.integrapmaa.service.AgricultorService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** RF01 - Cadastro de agricultores. */
@RestController
@RequestMapping("/api/agricultores")
@RequiredArgsConstructor
public class AgricultorController {

    private final AgricultorService service;

    @GetMapping
    public PaginaAgricultoresDTO listar(@RequestParam(required = false) String q,
                                        @RequestParam(defaultValue = "0") Integer page,
                                        @RequestParam(defaultValue = "10") Integer size,
                                        @RequestParam(defaultValue = "nome") String sort,
                                        @RequestParam(defaultValue = "ASC") String direction) {
        return service.listarPaginadoDTO(q, page, size, sort, direction);
    }

    @GetMapping("/{id}")
    public AgricultorConsultaDTO buscar(@PathVariable Long id) {
        return service.buscarPorIdDTO(id);
    }

    @PostMapping
    public ResponseEntity<AgricultorConsultaDTO> cadastrar(@Valid @RequestBody AgricultorCriacaoDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.cadastrarDTO(dto));
    }

    @PutMapping("/{id}")
    public AgricultorConsultaDTO editar(@PathVariable Long id, @Valid @RequestBody AgricultorAtualizacaoDTO dto) {
        return service.editarDTO(id, dto);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable Long id) {
        service.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
