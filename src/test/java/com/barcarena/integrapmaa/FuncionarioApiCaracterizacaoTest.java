package com.barcarena.integrapmaa;

import com.barcarena.integrapmaa.model.Funcionario;
import com.barcarena.integrapmaa.model.enums.Papel;
import com.barcarena.integrapmaa.repository.FuncionarioRepository;
import com.barcarena.integrapmaa.security.JwtService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:funcionario-api-caracterizacao;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.abrir-navegador=false",
        "spring.main.headless=true"
})
@AutoConfigureMockMvc
class FuncionarioApiCaracterizacaoTest {

    private static final String SENHA = "senha123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private FuncionarioRepository funcionarioRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private Funcionario administrador;
    private Funcionario atendente;

    @BeforeEach
    void preparar() {
        funcionarioRepository.deleteAll();
        administrador = funcionarioRepository.save(Funcionario.builder()
                .nome("Administrador Teste")
                .cargo("Administrador")
                .login("admin.funcionario.api")
                .senha(passwordEncoder.encode(SENHA))
                .papel(Papel.ADMINISTRADOR)
                .ativo(true)
                .build());
        atendente = funcionarioRepository.save(Funcionario.builder()
                .nome("Atendente Teste")
                .cargo("Atendente")
                .login("atendente.funcionario.api")
                .senha(passwordEncoder.encode(SENHA))
                .papel(Papel.FUNCIONARIO)
                .ativo(true)
                .build());
    }

    @Test
    void listagemExpoeContratoSemDadosSensiveis() throws Exception {
        JsonNode lista = getJson("/api/funcionarios", administrador);

        assertThat(lista).hasSize(2);
        JsonNode cadastrado = localizarPorId(lista, atendente.getId());
        assertContratoFuncionario(cadastrado);
        assertThat(cadastrado.get("login").asText()).isEqualTo("atendente.funcionario.api");
        assertThat(cadastrado.get("papel").asText()).isEqualTo("FUNCIONARIO");
        assertThat(cadastrado.get("administrador").asBoolean()).isFalse();
    }

    @Test
    void cadastroRetorna201ComContratoSemDadosSensiveis() throws Exception {
        String resposta = mockMvc.perform(post("/api/funcionarios")
                        .header("Authorization", bearer(administrador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Novo Funcionario","cargo":"Assistente",
                                 "login":"novo.funcionario","senha":"segredo123","papel":"FUNCIONARIO"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        JsonNode criado = objectMapper.readTree(resposta);
        assertContratoFuncionario(criado);
        assertThat(criado.get("id").asLong()).isPositive();
        assertThat(criado.get("nome").asText()).isEqualTo("Novo Funcionario");
        assertThat(criado.get("login").asText()).isEqualTo("novo.funcionario");
        assertThat(criado.get("ativo").asBoolean()).isTrue();

        Funcionario persistido = funcionarioRepository.findById(criado.get("id").asLong()).orElseThrow();
        assertThat(persistido.getSenha()).isNotEqualTo("segredo123");
    }

    @Test
    void edicaoEAlternanciaRetornamContratoSemDadosSensiveis() throws Exception {
        String edicao = mockMvc.perform(put("/api/funcionarios/" + atendente.getId())
                        .header("Authorization", bearer(administrador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Atendente Atualizado\",\"cargo\":\"Supervisor\","
                                + "\"papel\":\"FUNCIONARIO\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        JsonNode atualizado = objectMapper.readTree(edicao);
        assertContratoFuncionario(atualizado);
        assertThat(atualizado.get("nome").asText()).isEqualTo("Atendente Atualizado");
        assertThat(atualizado.get("cargo").asText()).isEqualTo("Supervisor");
        assertThat(atualizado.get("login").asText()).isEqualTo("atendente.funcionario.api");

        String alternado = mockMvc.perform(put(
                        "/api/funcionarios/" + atendente.getId() + "/alternar-ativo")
                        .header("Authorization", bearer(administrador)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        JsonNode desativado = objectMapper.readTree(alternado);
        assertContratoFuncionario(desativado);
        assertThat(desativado.get("ativo").asBoolean()).isFalse();
    }

    @Test
    void opcoesMantemContratoMinimo() throws Exception {
        JsonNode opcoes = getJson("/api/funcionarios/opcoes", atendente);

        assertThat(opcoes).hasSize(2);
        for (JsonNode opcao : opcoes) {
            assertThat(campos(opcao)).containsExactlyInAnyOrder("id", "nome", "cargo");
            assertThat(opcao.has("login")).isFalse();
            assertThat(opcao.has("papel")).isFalse();
            assertThat(opcao.has("senha")).isFalse();
            assertThat(opcao.has("ativo")).isFalse();
            assertThat(opcao.has("administrador")).isFalse();
        }
    }

    @Test
    void regrasDeAutorizacaoContinuamPreservadas() throws Exception {
        mockMvc.perform(get("/api/funcionarios").header("Authorization", bearer(atendente)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/funcionarios")
                        .header("Authorization", bearer(atendente))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Negado","cargo":"Cargo","login":"negado",
                                 "senha":"segredo123","papel":"FUNCIONARIO"}
                                """))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/funcionarios/opcoes")
                        .header("Authorization", bearer(atendente)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/funcionarios"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void cadastroIgnoraPropriedadesInternasEnviadasNoPayload() throws Exception {
        String resposta = mockMvc.perform(post("/api/funcionarios")
                        .header("Authorization", bearer(administrador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"id":999,"nome":"Novo Funcionario","cargo":"Assistente",
                                 "login":"novo.interno","senha":"segredo123","papel":"FUNCIONARIO",
                                 "ativo":false,"versaoSessao":42}
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        JsonNode criado = objectMapper.readTree(resposta);
        assertThat(criado.get("id").asLong()).isNotEqualTo(999L);
        assertThat(criado.get("ativo").asBoolean()).isTrue();

        Funcionario persistido = funcionarioRepository.findById(criado.get("id").asLong()).orElseThrow();
        assertThat(persistido.isAtivo()).isTrue();
        assertThat(persistido.getVersaoSessao()).isZero();
    }

    @Test
    void edicaoIgnoraCamposInternosELoginESenha() throws Exception {
        String senhaOriginal = atendente.getSenha();

        String resposta = mockMvc.perform(put("/api/funcionarios/" + atendente.getId())
                        .header("Authorization", bearer(administrador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"id":123,"nome":"Atendente Editado","cargo":"Supervisor",
                                 "papel":"FUNCIONARIO","login":"login.alterado","senha":"outra123",
                                 "ativo":false,"versaoSessao":99}
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        JsonNode atualizado = objectMapper.readTree(resposta);
        assertThat(atualizado.get("id").asLong()).isEqualTo(atendente.getId());
        assertThat(atualizado.get("login").asText()).isEqualTo("atendente.funcionario.api");
        assertThat(atualizado.get("nome").asText()).isEqualTo("Atendente Editado");
        assertThat(atualizado.get("papel").asText()).isEqualTo("FUNCIONARIO");
        assertThat(atualizado.get("ativo").asBoolean()).isTrue();

        Funcionario persistido = funcionarioRepository.findById(atendente.getId()).orElseThrow();
        assertThat(persistido.getLogin()).isEqualTo("atendente.funcionario.api");
        assertThat(persistido.getSenha()).isEqualTo(senhaOriginal);
        assertThat(persistido.isAtivo()).isTrue();
        assertThat(persistido.getVersaoSessao()).isZero();
    }

    @Test
    void alteracaoDePapelInvalidaSessoesAnteriores() throws Exception {
        String tokenAntes = bearer(atendente);

        mockMvc.perform(put("/api/funcionarios/" + atendente.getId())
                        .header("Authorization", bearer(administrador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Atendente Teste\",\"cargo\":\"Atendente\","
                                + "\"papel\":\"ADMINISTRADOR\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.papel").value("ADMINISTRADOR"));

        Funcionario persistido = funcionarioRepository.findById(atendente.getId()).orElseThrow();
        assertThat(persistido.getPapel()).isEqualTo(Papel.ADMINISTRADOR);
        assertThat(persistido.getVersaoSessao()).isEqualTo(1);

        mockMvc.perform(get("/api/auth/me").header("Authorization", tokenAntes))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protegeContraAutodesativacaoEAlteracaoDoProprioPapel() throws Exception {
        mockMvc.perform(put("/api/funcionarios/" + administrador.getId() + "/alternar-ativo")
                        .header("Authorization", bearer(administrador)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Voce nao pode desativar o proprio usuario"));

        mockMvc.perform(put("/api/funcionarios/" + administrador.getId())
                        .header("Authorization", bearer(administrador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Administrador Teste\",\"cargo\":\"Administrador\","
                                + "\"papel\":\"FUNCIONARIO\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value(
                        "Voce nao pode alterar o proprio nivel de acesso"));

        Funcionario persistido = funcionarioRepository.findById(administrador.getId()).orElseThrow();
        assertThat(persistido.isAtivo()).isTrue();
        assertThat(persistido.getPapel()).isEqualTo(Papel.ADMINISTRADOR);
    }

    @Test
    void desativacaoEReativacaoInvalidamSessoesDoAlvo() throws Exception {
        String tokenAntes = bearer(atendente);

        mockMvc.perform(put("/api/funcionarios/" + atendente.getId() + "/alternar-ativo")
                        .header("Authorization", bearer(administrador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(false));

        mockMvc.perform(get("/api/auth/me").header("Authorization", tokenAntes))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/funcionarios/" + atendente.getId() + "/alternar-ativo")
                        .header("Authorization", bearer(administrador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(true));
        assertThat(funcionarioRepository.findById(atendente.getId()).orElseThrow().isAtivo()).isTrue();
    }

    @Test
    void redefinicaoDeSenhaMantemContratoProprioEInvalidaSessoes() throws Exception {
        String tokenAntes = bearer(atendente);

        mockMvc.perform(put("/api/funcionarios/" + atendente.getId() + "/senha")
                        .header("Authorization", bearer(administrador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"senha\":\"novaSenha123\",\"nome\":\"Hack\","
                                + "\"papel\":\"ADMINISTRADOR\",\"ativo\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensagem").value("Senha redefinida com sucesso"));

        Funcionario persistido = funcionarioRepository.findById(atendente.getId()).orElseThrow();
        assertThat(passwordEncoder.matches("novaSenha123", persistido.getSenha())).isTrue();
        assertThat(persistido.getPapel()).isEqualTo(Papel.FUNCIONARIO);
        assertThat(persistido.isAtivo()).isTrue();
        assertThat(persistido.getVersaoSessao()).isEqualTo(1);

        mockMvc.perform(get("/api/auth/me").header("Authorization", tokenAntes))
                .andExpect(status().isUnauthorized());
    }

    private void assertContratoFuncionario(JsonNode funcionario) {
        assertThat(campos(funcionario)).containsExactlyInAnyOrder(
                "id", "nome", "cargo", "login", "papel", "ativo", "administrador");
        assertThat(funcionario.has("senha")).isFalse();
        assertThat(funcionario.has("versaoSessao")).isFalse();
        assertThat(funcionario.has("versao_sessao")).isFalse();
        assertThat(funcionario.has("hibernateLazyInitializer")).isFalse();
    }

    private JsonNode localizarPorId(JsonNode lista, Long id) {
        for (JsonNode item : lista) {
            if (item.get("id").asLong() == id) {
                return item;
            }
        }
        throw new AssertionError("Funcionario nao encontrado na listagem: " + id);
    }

    private JsonNode getJson(String url, Funcionario usuario) throws Exception {
        String resposta = mockMvc.perform(get(url).header("Authorization", bearer(usuario)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return objectMapper.readTree(resposta);
    }

    private List<String> campos(JsonNode node) {
        List<String> nomes = new ArrayList<>();
        Iterator<String> iterator = node.fieldNames();
        iterator.forEachRemaining(nomes::add);
        return nomes;
    }

    private String bearer(Funcionario funcionario) {
        return "Bearer " + jwtService.gerarToken(
                funcionario.getLogin(), funcionario.getPapel().name(),
                funcionario.getId(), funcionario.getVersaoSessao());
    }
}
