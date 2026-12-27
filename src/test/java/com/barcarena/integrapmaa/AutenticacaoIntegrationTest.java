package com.barcarena.integrapmaa;

import com.barcarena.integrapmaa.model.Funcionario;
import com.barcarena.integrapmaa.model.enums.Papel;
import com.barcarena.integrapmaa.repository.FuncionarioRepository;
import com.barcarena.integrapmaa.security.JwtService;
import com.barcarena.integrapmaa.service.FuncionarioService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.time.Instant;
import java.util.Date;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes de integracao da autenticacao HTTP.
 *
 * Cobrem o contrato real da cadeia do Spring Security (filtro JWT + ponto de
 * entrada 401 + handler 403) e o endpoint /api/auth/me, usando tokens emitidos
 * pelo proprio JwtService.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:integrapmaa-test;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.abrir-navegador=false",
        "spring.main.headless=true"
})
@AutoConfigureMockMvc
class AutenticacaoIntegrationTest {

    private static final String SENHA = "senha123";
    private static final String SENHA_NOVA = "novaSenha123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private FuncionarioRepository funcionarioRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private FuncionarioService funcionarioService;

    @Value("${jwt.secret}")
    private String segredo;

    private Funcionario administrador;
    private Funcionario funcionario;
    private Funcionario inativo;

    @BeforeEach
    void prepararFuncionarios() {
        funcionarioRepository.deleteAll();

        administrador = funcionarioRepository.save(Funcionario.builder()
                .nome("Admin Teste")
                .cargo("Administrador")
                .login("admin.teste")
                .senha(passwordEncoder.encode(SENHA))
                .papel(Papel.ADMINISTRADOR)
                .ativo(true)
                .build());

        funcionario = funcionarioRepository.save(Funcionario.builder()
                .nome("Funcionario Teste")
                .cargo("Atendente")
                .login("funcionario.teste")
                .senha(passwordEncoder.encode(SENHA))
                .papel(Papel.FUNCIONARIO)
                .ativo(true)
                .build());

        inativo = funcionarioRepository.save(Funcionario.builder()
                .nome("Inativo Teste")
                .cargo("Atendente")
                .login("inativo.teste")
                .senha(passwordEncoder.encode(SENHA))
                .papel(Papel.FUNCIONARIO)
                .ativo(false)
                .build());
    }

    // ---------------------------------------------------------------- login

    @Test
    void loginValidoRetornaTokenEDadosDoUsuario() throws Exception {
        var resposta = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoLogin(administrador.getLogin(), SENHA)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.id").value(administrador.getId()))
                .andExpect(jsonPath("$.nome").value("Admin Teste"))
                .andExpect(jsonPath("$.cargo").value("Administrador"))
                .andExpect(jsonPath("$.papel").value("ADMINISTRADOR"))
                .andExpect(jsonPath("$.senha").doesNotExist());
        String respostaJson = resposta.andReturn().getResponse().getContentAsString();
        var payload = jwtService.validar(com.fasterxml.jackson.databind.json.JsonMapper.builder()
                .build().readTree(respostaJson).get("token").asText());
        org.assertj.core.api.Assertions.assertThat(payload.versaoSessao())
                .isEqualTo(administrador.getVersaoSessao());
    }

    @Test
    void loginComSenhaIncorretaRetorna401() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoLogin(administrador.getLogin(), "senhaErrada")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensagem").value("Login ou senha invalidos"));
    }

    @Test
    void loginDeUsuarioInativoContinuaRetornando403() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoLogin(inativo.getLogin(), SENHA)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensagem").isNotEmpty());
    }

    // ------------------------------------------------------- 401 x 403 na API

    @Test
    void requisicaoSemTokenRetorna401ComMensagem() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.mensagem").isNotEmpty())
                .andExpect(content().string(not(containsString("Exception"))));
    }

    @Test
    void endpointProtegidoSemTokenRetorna401() throws Exception {
        mockMvc.perform(get("/api/agricultores"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensagem").isNotEmpty());
    }

    @Test
    void tokenInvalidoRetorna401() throws Exception {
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer token-invalido"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensagem").isNotEmpty());
    }

    @Test
    void tokenComAssinaturaInvalidaRetorna401() throws Exception {
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + tokenComOutraAssinatura(funcionario)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void editarSemAlterarPapelNaoInvalidaSessoes() throws Exception {
        String tokenAntes = bearer(funcionario);
        mockMvc.perform(put("/api/funcionarios/" + funcionario.getId())
                        .header("Authorization", bearer(administrador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Nome atualizado\",\"cargo\":\"Atendente\","
                                + "\"papel\":\"FUNCIONARIO\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/auth/me").header("Authorization", tokenAntes))
                .andExpect(status().isOk());
    }

    @Test
    void tokenExpiradoRetorna401() throws Exception {
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + tokenExpirado(funcionario)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensagem").isNotEmpty());
    }

    @Test
    void usuarioAutenticadoComPermissaoAcessaRecurso() throws Exception {
        mockMvc.perform(get("/api/agricultores")
                        .header("Authorization", bearer(funcionario)))
                .andExpect(status().isOk());
    }

    @Test
    void incrementosConcorrentesDaVersaoNaoSePerdem() throws Exception {
        long versaoInicial = funcionario.getVersaoSessao();
        int quantidade = 6;
        var inicio = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(quantidade);
        try {
            var tarefas = java.util.stream.IntStream.range(0, quantidade)
                    .mapToObj(ignorado -> executor.submit(() -> {
                        inicio.await();
                        funcionarioService.invalidarSessoes(funcionario.getId());
                        return null;
                    }))
                    .toList();
            inicio.countDown();
            for (var tarefa : tarefas) tarefa.get();
        } finally {
            executor.shutdownNow();
        }

        org.assertj.core.api.Assertions.assertThat(
                funcionarioRepository.findById(funcionario.getId()).orElseThrow().getVersaoSessao())
                .isEqualTo(versaoInicial + quantidade);
    }

    @Test
    void usuarioAutenticadoSemPermissaoRecebe403() throws Exception {
        mockMvc.perform(get("/api/funcionarios")
                        .header("Authorization", bearer(funcionario)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.mensagem").isNotEmpty())
                .andExpect(content().string(not(containsString("Exception"))));
    }

    @Test
    void administradorAcessaRecursoExclusivo() throws Exception {
        mockMvc.perform(get("/api/funcionarios")
                        .header("Authorization", bearer(administrador)))
                .andExpect(status().isOk());
    }

    // ------------------------------------------------------------- /auth/me

    @Test
    void meComTokenValidoRetornaDadosSemInformacoesSensiveis() throws Exception {
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", bearer(administrador)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(administrador.getId()))
                .andExpect(jsonPath("$.nome").value("Admin Teste"))
                .andExpect(jsonPath("$.cargo").value("Administrador"))
                .andExpect(jsonPath("$.papel").value("ADMINISTRADOR"))
                .andExpect(jsonPath("$.token").doesNotExist())
                .andExpect(jsonPath("$.senha").doesNotExist())
                .andExpect(content().string(not(containsString(administrador.getSenha()))))
                .andExpect(content().string(not(containsString("token"))));
    }

    @Test
    void meSemTokenRetorna401() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensagem").isNotEmpty());
    }

    @Test
    void meDeUsuarioRemovidoRetorna401() throws Exception {
        String token = bearer(funcionario);
        funcionarioRepository.deleteById(funcionario.getId());

        mockMvc.perform(get("/api/auth/me").header("Authorization", token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensagem").isNotEmpty());
    }

    @Test
    void tokenDeUsuarioInativoRetorna401() throws Exception {
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", bearer(inativo)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensagem").isNotEmpty());
    }

    @Test
    void meIgnoraIdentificacaoEnviadaPeloCliente() throws Exception {
        mockMvc.perform(get("/api/auth/me")
                        .param("id", String.valueOf(administrador.getId()))
                        .param("login", administrador.getLogin())
                        .header("Authorization", bearer(funcionario)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(funcionario.getId()))
                .andExpect(jsonPath("$.nome").value("Funcionario Teste"))
                .andExpect(jsonPath("$.papel").value("FUNCIONARIO"));
    }

    // -------------------------------------------------------- troca de senha

    @Test
    void trocaDeSenhaContinuaFuncionando() throws Exception {
        String tokenAntigo = bearer(funcionario);
        mockMvc.perform(post("/api/auth/trocar-senha")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", tokenAntigo)
                        .content("{\"senhaAtual\":\"" + SENHA + "\",\"novaSenha\":\"" + SENHA_NOVA + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensagem").value("Senha alterada com sucesso"));

        mockMvc.perform(get("/api/auth/me").header("Authorization", tokenAntigo))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoLogin(funcionario.getLogin(), SENHA_NOVA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void tokenComVersaoAntigaRetorna401() throws Exception {
        String tokenAntigo = bearer(funcionario);
        funcionario.setVersaoSessao(funcionario.getVersaoSessao() + 1);
        funcionarioRepository.saveAndFlush(funcionario);

        mockMvc.perform(get("/api/auth/me").header("Authorization", tokenAntigo))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutInvalidaTodasAsSessoesDoFuncionario() throws Exception {
        String primeiroToken = bearer(funcionario);
        String segundoToken = bearer(funcionario);
        mockMvc.perform(post("/api/auth/logout").header("Authorization", primeiroToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensagem").isNotEmpty());

        mockMvc.perform(get("/api/auth/me").header("Authorization", primeiroToken))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/auth/me").header("Authorization", segundoToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void redefinicaoAdministrativaInvalidaSessoesAnteriores() throws Exception {
        String tokenAntigo = bearer(funcionario);
        mockMvc.perform(put("/api/funcionarios/" + funcionario.getId() + "/senha")
                        .header("Authorization", bearer(administrador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"senha\":\"" + SENHA_NOVA + "\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/auth/me").header("Authorization", tokenAntigo))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void alteracaoEfetivaDePerfilInvalidaSessoesAnteriores() throws Exception {
        String tokenAntigo = bearer(funcionario);
        mockMvc.perform(put("/api/funcionarios/" + funcionario.getId())
                        .header("Authorization", bearer(administrador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Funcionario Teste\",\"cargo\":\"Atendente\","
                                + "\"papel\":\"ADMINISTRADOR\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/auth/me").header("Authorization", tokenAntigo))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenNaoConservaPapelAdministrativoDoClaim() throws Exception {
        String tokenPapelAntigo = "Bearer " + jwtService.gerarToken(
                funcionario.getLogin(),
                Papel.ADMINISTRADOR.name(),
                funcionario.getId(),
                funcionario.getVersaoSessao());

        mockMvc.perform(get("/api/funcionarios").header("Authorization", tokenPapelAntigo))
                .andExpect(status().isForbidden());
    }

    @Test
    void desativarEReativarNaoRestauraTokensAntigos() throws Exception {
        String tokenAntigo = bearer(funcionario);
        MockHttpServletRequestBuilder alternar = put(
                "/api/funcionarios/" + funcionario.getId() + "/alternar-ativo")
                .header("Authorization", bearer(administrador));

        mockMvc.perform(alternar).andExpect(status().isOk());
        mockMvc.perform(get("/api/auth/me").header("Authorization", tokenAntigo))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(alternar).andExpect(status().isOk());
        mockMvc.perform(get("/api/auth/me").header("Authorization", tokenAntigo))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoLogin(funcionario.getLogin(), SENHA)))
                .andExpect(status().isOk());
    }

    @Test
    void trocaDeSenhaComSenhaAtualIncorretaRetorna400() throws Exception {
        mockMvc.perform(post("/api/auth/trocar-senha")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", bearer(funcionario))
                        .content("{\"senhaAtual\":\"errada\",\"novaSenha\":\"" + SENHA_NOVA + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Senha atual incorreta"));
    }

    // ------------------------------------------------------ endpoints publicos

    @Test
    void endpointsPublicosContinuamAcessiveisSemToken() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/js/auth.js"))
                .andExpect(status().isOk());
    }

    // -------------------------------------------------------------- helpers

    private String bearer(Funcionario dono) {
        return "Bearer " + jwtService.gerarToken(
                dono.getLogin(), dono.getPapel().name(), dono.getId(), dono.getVersaoSessao());
    }

    private String corpoLogin(String login, String senha) {
        return "{\"login\":\"" + login + "\",\"senha\":\"" + senha + "\"}";
    }

    private Key chave(byte[] segredoUsado) {
        return Keys.hmacShaKeyFor(segredoUsado);
    }

    private String tokenExpirado(Funcionario dono) {
        return Jwts.builder()
                .setSubject(dono.getLogin())
                .claim("papel", dono.getPapel().name())
                .claim("id", dono.getId())
                .setIssuedAt(Date.from(Instant.now().minusSeconds(7200)))
                .setExpiration(Date.from(Instant.now().minusSeconds(3600)))
                .signWith(chave(segredo.getBytes(StandardCharsets.UTF_8)), SignatureAlgorithm.HS256)
                .compact();
    }

    private String tokenComOutraAssinatura(Funcionario dono) {
        byte[] outraChave = "chave-de-teste-diferente-com-tamanho-suficiente-para-hs256"
                .getBytes(StandardCharsets.UTF_8);
        return Jwts.builder()
                .setSubject(dono.getLogin())
                .claim("papel", dono.getPapel().name())
                .claim("id", dono.getId())
                .setIssuedAt(new Date())
                .setExpiration(Date.from(Instant.now().plusSeconds(3600)))
                .signWith(chave(outraChave), SignatureAlgorithm.HS256)
                .compact();
    }
}
