package com.barcarena.integrapmaa.controller;

import com.barcarena.integrapmaa.dto.ProdutoAtualizacaoDTO;
import com.barcarena.integrapmaa.dto.ProdutoCriacaoDTO;
import com.barcarena.integrapmaa.dto.ProdutoRespostaDTO;
import com.barcarena.integrapmaa.mapper.ProdutoMapper;
import com.barcarena.integrapmaa.model.Produto;
import com.barcarena.integrapmaa.service.ProdutoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** RF03 - Cadastro de produtos. */
@RestController
@RequestMapping("/api/produtos")
@RequiredArgsConstructor
public class ProdutoController {

    private final ProdutoService service;
    private final ProdutoMapper mapper;

    @GetMapping
    public List<ProdutoRespostaDTO> listar(@RequestParam(required = false) String q) {
        return service.listarAtivos(q).stream()
                .map(mapper::toProdutoRespostaDTO)
                .toList();
    }

    @GetMapping("/{id}")
    public ProdutoRespostaDTO buscar(@PathVariable Long id) {
        return mapper.toProdutoRespostaDTO(service.buscarPorId(id));
    }

    @PostMapping
    public ResponseEntity<ProdutoRespostaDTO> cadastrar(@Valid @RequestBody ProdutoCriacaoDTO dto) {
        Produto produto = service.cadastrar(mapper.toProduto(dto));
        return ResponseEntity.status(HttpStatus.CREATED).body(mapper.toProdutoRespostaDTO(produto));
    }

    @PutMapping("/{id}")
    public ProdutoRespostaDTO editar(@PathVariable Long id, @Valid @RequestBody ProdutoAtualizacaoDTO dto) {
        return mapper.toProdutoRespostaDTO(service.editar(id, mapper.toProduto(dto)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable Long id) {
        service.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
