package com.barcarena.integrapmaa.controller;

import com.barcarena.integrapmaa.dto.FuncionarioRespostaDTO;
import com.barcarena.integrapmaa.dto.FuncionarioResumoDTO;
import com.barcarena.integrapmaa.model.enums.Papel;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.barcarena.integrapmaa.security.FuncionarioAutenticado;
import com.barcarena.integrapmaa.service.FuncionarioService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** RF07 - Controle administrativo. */
@RestController
@RequestMapping("/api/funcionarios")
@RequiredArgsConstructor
public class FuncionarioController {

    private final FuncionarioService service;

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record NovoFuncionario(String nome, String cargo, String login, String senha, Papel papel) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record EdicaoFuncionario(String nome, String cargo, Papel papel) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record NovaSenha(String senha) {}

    @GetMapping
    public List<FuncionarioRespostaDTO> listar() {
        return service.listarDTO();
    }

    /** Lista minima para selecao (ex.: "Recebido por"); somente funcionarios ativos. */
    @GetMapping("/opcoes")
    public List<FuncionarioResumoDTO> opcoes() {
        return service.listarOpcoes();
    }

    @PostMapping
    public ResponseEntity<FuncionarioRespostaDTO> conceder(@RequestBody NovoFuncionario req) {
        FuncionarioRespostaDTO criado = service.concederDTO(
                req.nome(), req.cargo(), req.login(), req.senha(), req.papel());
        return ResponseEntity.status(HttpStatus.CREATED).body(criado);
    }

    @PutMapping("/{id}")
    public FuncionarioRespostaDTO editar(@PathVariable Long id,
                                         @RequestBody EdicaoFuncionario req,
                                         @AuthenticationPrincipal FuncionarioAutenticado funcionario) {
        return service.editarDTO(id, req.nome(), req.cargo(), req.papel(), funcionario.id());
    }

    @PutMapping("/{id}/alternar-ativo")
    public FuncionarioRespostaDTO alternarAtivo(@PathVariable Long id,
                                                @AuthenticationPrincipal FuncionarioAutenticado funcionario) {
        return service.alternarAtivoDTO(id, funcionario.id());
    }

    @PutMapping("/{id}/senha")
    public ResponseEntity<Map<String, String>> redefinirSenha(@PathVariable Long id,
                                                              @RequestBody NovaSenha req) {
        service.redefinirSenha(id, req.senha());
        return ResponseEntity.ok(Map.of("mensagem", "Senha redefinida com sucesso"));
    }
}
