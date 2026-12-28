package com.barcarena.integrapmaa.controller;

import com.barcarena.integrapmaa.dto.BeneficiarioAtualizacaoDTO;
import com.barcarena.integrapmaa.dto.BeneficiarioCriacaoDTO;
import com.barcarena.integrapmaa.dto.BeneficiarioRespostaDTO;
import com.barcarena.integrapmaa.service.BeneficiarioService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** RF02 - Cadastro de beneficiarios. */
@RestController
@RequestMapping("/api/beneficiarios")
@RequiredArgsConstructor
public class BeneficiarioController {

    private final BeneficiarioService service;

    @GetMapping
    public List<BeneficiarioRespostaDTO> listar() {
        return service.listarAtivosDTO();
    }

    @GetMapping("/{id}")
    public BeneficiarioRespostaDTO buscar(@PathVariable Long id) {
        return service.buscarPorIdDTO(id);
    }

    @PostMapping
    public ResponseEntity<BeneficiarioRespostaDTO> cadastrar(@Valid @RequestBody BeneficiarioCriacaoDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.cadastrarDTO(dto));
    }

    @PutMapping("/{id}")
    public BeneficiarioRespostaDTO editar(@PathVariable Long id, @Valid @RequestBody BeneficiarioAtualizacaoDTO dto) {
        return service.editarDTO(id, dto);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable Long id) {
        service.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
