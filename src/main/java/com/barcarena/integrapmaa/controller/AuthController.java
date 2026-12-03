package com.barcarena.integrapmaa.controller;

import com.barcarena.integrapmaa.model.Funcionario;
import com.barcarena.integrapmaa.repository.FuncionarioRepository;
import com.barcarena.integrapmaa.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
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
                funcionario.getLogin(), funcionario.getPapel().name(), funcionario.getId()));
        resposta.putAll(dadosDoUsuario(funcionario));
        return ResponseEntity.ok(resposta);
    }

    /**
     * Dados do usuario dono do token enviado em Authorization.
     * O usuario e identificado apenas pelo Principal autenticado; nenhum
     * parametro do cliente escolhe quem sera consultado.
     */
    @GetMapping("/me")
    public ResponseEntity<?> me(Principal principal) {
        if (principal == null) {
            return ResponseEntity.status(401).body(Map.of("mensagem", MENSAGEM_SESSAO_INVALIDA));
        }

        Funcionario funcionario = funcionarioRepository.findByLogin(principal.getName()).orElse(null);
        if (funcionario == null) {
            return ResponseEntity.status(401).body(Map.of("mensagem", MENSAGEM_SESSAO_INVALIDA));
        }
        if (!funcionario.isAtivo()) {
            return ResponseEntity.status(403).body(Map.of("mensagem", MENSAGEM_USUARIO_INATIVO));
        }

        return ResponseEntity.ok(dadosDoUsuario(funcionario));
    }

    /** Permite que o proprio usuario troque sua senha. */
    @PostMapping("/trocar-senha")
    public ResponseEntity<?> trocarSenha(@RequestBody TrocaSenhaRequest req, Principal principal) {
        Funcionario funcionario = funcionarioRepository.findByLogin(principal.getName()).orElse(null);
        if (funcionario == null) {
            return ResponseEntity.status(401).body(Map.of("mensagem", MENSAGEM_SESSAO_INVALIDA));
        }
        if (!passwordEncoder.matches(req.senhaAtual(), funcionario.getSenha())) {
            return ResponseEntity.badRequest().body(Map.of("mensagem", "Senha atual incorreta"));
        }
        if (req.novaSenha() == null || req.novaSenha().length() < 6) {
            return ResponseEntity.badRequest().body(Map.of("mensagem",
                    "A nova senha deve ter no minimo 6 caracteres"));
        }
        funcionario.setSenha(passwordEncoder.encode(req.novaSenha()));
        funcionarioRepository.save(funcionario);
        return ResponseEntity.ok(Map.of("mensagem", "Senha alterada com sucesso"));
    }

    /** Dados de apresentacao do usuario; nunca inclui token, senha ou hash. */
    private static Map<String, Object> dadosDoUsuario(Funcionario funcionario) {
        Map<String, Object> dados = new LinkedHashMap<>();
        dados.put("id", funcionario.getId());
        dados.put("nome", funcionario.getNome());
        dados.put("cargo", funcionario.getCargo());
        dados.put("papel", funcionario.getPapel().name());
        return dados;
    }
}
