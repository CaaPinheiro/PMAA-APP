package com.barcarena.integrapmaa.controller;

import com.barcarena.integrapmaa.model.Funcionario;
import com.barcarena.integrapmaa.repository.FuncionarioRepository;
import com.barcarena.integrapmaa.security.FuncionarioAutenticado;
import com.barcarena.integrapmaa.security.JwtService;
import com.barcarena.integrapmaa.service.FuncionarioService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private static final String MENSAGEM_USUARIO_INATIVO =
            "Este usuario esta desativado. Procure um administrador.";
    private static final String MENSAGEM_SESSAO_INVALIDA = "Sessao invalida";

    private final FuncionarioRepository funcionarioRepository;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    private final FuncionarioService funcionarioService;

    public record LoginRequest(String login, String senha) {}
    public record TrocaSenhaRequest(String senhaAtual, String novaSenha) {}

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest req) {
        Funcionario funcionario = funcionarioRepository.findByLogin(req.login()).orElse(null);

        if (funcionario == null || !passwordEncoder.matches(req.senha(), funcionario.getSenha())) {
            return ResponseEntity.status(401).body(Map.of("mensagem", "Login ou senha invalidos"));
        }
        if (!funcionario.isAtivo()) {
            return ResponseEntity.status(403).body(Map.of("mensagem", MENSAGEM_USUARIO_INATIVO));
        }

        Map<String, Object> resposta = new LinkedHashMap<>();
        resposta.put("token", jwtService.gerarToken(
                funcionario.getLogin(),
                funcionario.getPapel().name(),
                funcionario.getId(),
                funcionario.getVersaoSessao()));
        resposta.putAll(dadosDoUsuario(funcionario));
        return ResponseEntity.ok(resposta);
    }

    /**
     * Dados do usuario dono do token enviado em Authorization.
     * O usuario e identificado apenas pelo Principal autenticado; nenhum
     * parametro do cliente escolhe quem sera consultado.
     */
    @GetMapping("/me")
    public ResponseEntity<?> me(@AuthenticationPrincipal FuncionarioAutenticado funcionario) {
        if (funcionario == null) {
            return ResponseEntity.status(401).body(Map.of("mensagem", MENSAGEM_SESSAO_INVALIDA));
        }

        return ResponseEntity.ok(dadosDoUsuario(
                funcionario.id(), funcionario.nome(), funcionario.cargo(), funcionario.papel().name()));
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout(@AuthenticationPrincipal FuncionarioAutenticado funcionario) {
        if (funcionario == null) {
            return ResponseEntity.status(401).body(Map.of("mensagem", MENSAGEM_SESSAO_INVALIDA));
        }
        funcionarioService.invalidarSessoes(funcionario.id());
        return ResponseEntity.ok(Map.of("mensagem", "Todas as sessoes foram encerradas"));
    }

    /** Permite que o proprio usuario troque sua senha. */
    @PostMapping("/trocar-senha")
    public ResponseEntity<?> trocarSenha(@RequestBody TrocaSenhaRequest req,
                                         @AuthenticationPrincipal FuncionarioAutenticado funcionario) {
        if (funcionario == null) {
            return ResponseEntity.status(401).body(Map.of("mensagem", MENSAGEM_SESSAO_INVALIDA));
        }
        funcionarioService.trocarSenha(funcionario.id(), req.senhaAtual(), req.novaSenha());
        return ResponseEntity.ok(Map.of("mensagem", "Senha alterada com sucesso"));
    }

    /** Dados de apresentacao do usuario; nunca inclui token, senha ou hash. */
    private static Map<String, Object> dadosDoUsuario(Funcionario funcionario) {
        return dadosDoUsuario(
                funcionario.getId(), funcionario.getNome(), funcionario.getCargo(), funcionario.getPapel().name());
    }

    private static Map<String, Object> dadosDoUsuario(Long id, String nome, String cargo, String papel) {
        Map<String, Object> dados = new LinkedHashMap<>();
        dados.put("id", id);
        dados.put("nome", nome);
        dados.put("cargo", cargo);
        dados.put("papel", papel);
        return dados;
    }
}
