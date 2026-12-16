package com.barcarena.integrapmaa.controller;

import com.barcarena.integrapmaa.dto.AgricultorAtualizacaoDTO;
import com.barcarena.integrapmaa.dto.AgricultorCriacaoDTO;
import com.barcarena.integrapmaa.dto.AgricultorConsultaDTO;
import com.barcarena.integrapmaa.dto.PaginaAgricultoresDTO;
import com.barcarena.integrapmaa.mapper.AgricultorMapper;
import com.barcarena.integrapmaa.model.Agricultor;
import com.barcarena.integrapmaa.service.AgricultorService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashSet;

/** RF01 - Cadastro de agricultores. */
@RestController
@RequestMapping("/api/agricultores")
@RequiredArgsConstructor
public class AgricultorController {

    private final AgricultorService service;
    private final AgricultorMapper mapper;

    @GetMapping
    public PaginaAgricultoresDTO listar(@RequestParam(required = false) String q,
                                        @RequestParam(defaultValue = "0") Integer page,
                                        @RequestParam(defaultValue = "10") Integer size,
                                        @RequestParam(defaultValue = "nome") String sort,
                                        @RequestParam(defaultValue = "ASC") String direction) {
        Page<Agricultor> pagina =
                service.buscarPaginado(q, page, size, sort, direction);
        return new PaginaAgricultoresDTO(
                pagina.getContent().stream().map(mapper::toAgricultorDTO).toList(),
                pagina.getNumber(),
                pagina.getSize(),
                pagina.getTotalElements(),
                pagina.getTotalPages(),
                pagina.isFirst(),
                pagina.isLast());
    }

    @GetMapping("/{id}")
    public AgricultorConsultaDTO buscar(@PathVariable Long id) {
        return mapper.toAgricultorDTO(service.buscarPorId(id));
    }

    @PostMapping
    public ResponseEntity<AgricultorConsultaDTO> cadastrar(@Valid @RequestBody AgricultorCriacaoDTO dto) {
        var salvo = service.cadastrar(mapper.toAgricultor(dto));
        return ResponseEntity.status(HttpStatus.CREATED).body(mapper.toAgricultorDTO(salvo));
    }

    @PutMapping("/{id}")
    public AgricultorConsultaDTO editar(@PathVariable Long id, @Valid @RequestBody AgricultorAtualizacaoDTO dto) {
        var produtosRemovidos = dto.produtosRemovidos() == null
                ? null
                : new LinkedHashSet<>(dto.produtosRemovidos());
        return mapper.toAgricultorDTO(
                service.editar(id, mapper.toAgricultor(dto), produtosRemovidos));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable Long id) {
        service.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
