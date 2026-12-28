package com.barcarena.integrapmaa.controller;

import com.barcarena.integrapmaa.dto.PagamentoResponse;
import com.barcarena.integrapmaa.model.Pagamento;
import com.barcarena.integrapmaa.security.FuncionarioAutenticado;
import com.barcarena.integrapmaa.service.PagamentoService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Autorizacao de pagamentos - restrito a administradores. */
@RestController
@RequestMapping("/api/pagamentos")
@RequiredArgsConstructor
public class PagamentoController {

    private final PagamentoService service;

    public record AutorizacaoRequest(
            @NotNull @Positive Long agricultorId,
            @NotNull @Min(1) @Max(12) Integer mes,
            @NotNull @Min(2000) @Max(2100) Integer ano
    ) {}

    @GetMapping
    public List<PagamentoResponse> listar(@RequestParam(required = false) Long agricultorId) {
        List<Pagamento> pagamentos = agricultorId == null
                ? service.listarTodos()
                : service.listarPorAgricultor(agricultorId);
        return pagamentos.stream().map(PagamentoResponse::de).toList();
    }

    @GetMapping("/{id}")
    public PagamentoResponse buscar(@PathVariable Long id) {
        return PagamentoResponse.de(service.buscarPorId(id));
    }

    @PostMapping("/autorizar")
    public ResponseEntity<PagamentoResponse> autorizar(@Valid @RequestBody AutorizacaoRequest req,
                                                       @AuthenticationPrincipal FuncionarioAutenticado funcionario) {
        Pagamento pagamento = service.autorizar(
                req.agricultorId(), req.mes(), req.ano(), funcionario.login());
        return ResponseEntity.status(HttpStatus.CREATED).body(
                PagamentoResponse.de(pagamento));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> cancelar(@PathVariable Long id) {
        service.cancelar(id);
        return ResponseEntity.noContent().build();
    }
}
