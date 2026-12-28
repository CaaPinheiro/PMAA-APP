package com.barcarena.integrapmaa;

import com.barcarena.integrapmaa.model.Beneficiario;
import com.barcarena.integrapmaa.model.Funcionario;
import com.barcarena.integrapmaa.model.enums.Papel;
import com.barcarena.integrapmaa.repository.BeneficiarioRepository;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:beneficiario-api-caracterizacao;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.abrir-navegador=false",
        "spring.main.headless=true"
})
@AutoConfigureMockMvc
class BeneficiarioApiCaracterizacaoTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private BeneficiarioRepository beneficiarioRepository;

    @Autowired
    private FuncionarioRepository funcionarioRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Funcionario funcionario;

    @BeforeEach
    void preparar() {
        beneficiarioRepository.deleteAll();
        funcionarioRepository.deleteAll();
        funcionario = funcionarioRepository.save(Funcionario.builder()
                .nome("Atendente Beneficiários")
                .cargo("Atendente")
                .login("atendente.beneficiarios")
                .senha(passwordEncoder.encode("senha123"))
                .papel(Papel.FUNCIONARIO)
                .ativo(true)
                .build());
    }

    @Test
    void cadastroEdicaoConsultaEListagemPreservamBairroEContratoSemLocalidade() throws Exception {
        String criacao = respostaCriacao(payload("Rua A", "10", "Casa 1", "Centro", "Barcarena", "PA", "68447000"));
        JsonNode criado = objectMapper.readTree(criacao);
        long id = criado.get("id").asLong();

        assertEndereco(criado, "Rua A", "10", "Casa 1", "Centro", "Barcarena", "PA", "68447000");
        assertThat(criado.get("endereco").has("localidadeRegiao")).isFalse();

        String edicao = mockMvc.perform(put("/api/beneficiarios/" + id)
                        .header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(payload("Rua B", "22", "Apto 3", "Vila Nova", "Abaetetuba", "PA", "68440000"))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode atualizado = objectMapper.readTree(edicao);

        assertEndereco(atualizado, "Rua B", "22", "Apto 3", "Vila Nova", "Abaetetuba", "PA", "68440000");
        assertThat(atualizado.get("endereco").has("localidadeRegiao")).isFalse();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT bairro_comunidade FROM beneficiarios WHERE id = ?", String.class, id))
                .isEqualTo("Vila Nova");

        JsonNode consultado = objectMapper.readTree(mockMvc.perform(get("/api/beneficiarios/" + id)
                        .header("Authorization", bearer()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertEndereco(consultado, "Rua B", "22", "Apto 3", "Vila Nova", "Abaetetuba", "PA", "68440000");

        JsonNode listagem = objectMapper.readTree(mockMvc.perform(get("/api/beneficiarios")
                        .header("Authorization", bearer()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(listagem).hasSize(1);
        assertEndereco(listagem.get(0), "Rua B", "22", "Apto 3", "Vila Nova", "Abaetetuba", "PA", "68440000");
        assertThat(listagem.get(0).get("endereco").has("localidadeRegiao")).isFalse();
    }

    @Test
    void schemaNaoContemLocalidadeEMantemOsCamposDoEndereco() {
        assertThat(colunaExiste("beneficiarios", "localidade_regiao")).isFalse();
        assertThat(colunaExiste("beneficiarios", "bairro_comunidade")).isTrue();
        assertThat(colunaExiste("beneficiarios", "logradouro")).isTrue();
        assertThat(colunaExiste("beneficiarios", "cidade")).isTrue();
        assertThat(colunaExiste("beneficiarios", "uf")).isTrue();
        assertThat(colunaExiste("beneficiarios", "cep")).isTrue();
    }

    @Test
    void cadastroConsultaEListagemExpoemOContratoSemCamposInternos() throws Exception {
        JsonNode criado = objectMapper.readTree(
                respostaCriacao(payload("Rua A", "10", "Casa 1", "Centro", "Barcarena", "PA", "68447000")));
        long id = criado.get("id").asLong();

        JsonNode consultado = objectMapper.readTree(mockMvc.perform(get("/api/beneficiarios/" + id)
                        .header("Authorization", bearer()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));

        JsonNode listagem = objectMapper.readTree(mockMvc.perform(get("/api/beneficiarios")
                        .header("Authorization", bearer()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));

        assertContratoBeneficiario(criado);
        assertContratoBeneficiario(consultado);
        assertThat(listagem).hasSize(1);
        assertContratoBeneficiario(listagem.get(0));
    }

    @Test
    void cadastroSemCamposObrigatoriosRetorna400SemPersistir() throws Exception {
        mockMvc.perform(post("/api/beneficiarios")
                        .header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"responsavel\":\"Maria da Silva\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Nome da entidade e obrigatorio"));

        mockMvc.perform(post("/api/beneficiarios")
                        .header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Entidade\",\"responsavel\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Responsavel e obrigatorio"));

        assertThat(beneficiarioRepository.count()).isZero();
    }

    @Test
    void cadastroComPayloadMinimoAceitaCamposOpcionaisAusentes() throws Exception {
        JsonNode criado = objectMapper.readTree(respostaCriacao(Map.of(
                "nome", "Entidade Mínima",
                "responsavel", "João")));

        assertThat(criado.get("email").isNull()).isTrue();
        assertThat(criado.get("telefone").isNull()).isTrue();
        assertThat(criado.get("endereco").isNull()).isTrue();
        assertThat(criado.get("publicoAtendido")).hasSize(0);
        assertThat(criado.get("refeicoesOfertadas")).hasSize(0);
    }

    @Test
    void cadastroIgnoraPropriedadesInternasEnviadasNoPayload() throws Exception {
        Map<String, Object> requisicao = new java.util.LinkedHashMap<>(
                payload("Rua A", "10", "Casa 1", "Centro", "Barcarena", "PA", "68447000"));
        requisicao.put("id", 999);
        requisicao.put("ativo", false);
        requisicao.put("versaoSessao", 42);

        JsonNode criado = objectMapper.readTree(respostaCriacao(requisicao));

        assertThat(criado.get("id").asLong()).isNotEqualTo(999L);
        assertThat(criado.get("ativo").asBoolean()).isTrue();
        Beneficiario persistido = beneficiarioRepository.findById(criado.get("id").asLong()).orElseThrow();
        assertThat(persistido.isAtivo()).isTrue();
    }

    @Test
    void edicaoIgnoraPropriedadesInternasEPreservaSituacao() throws Exception {
        long id = objectMapper.readTree(
                respostaCriacao(payload("Rua A", "10", "Casa 1", "Centro", "Barcarena", "PA", "68447000")))
                .get("id").asLong();

        Map<String, Object> requisicao = new java.util.LinkedHashMap<>(
                payload("Rua B", "22", "Apto 3", "Vila Nova", "Abaetetuba", "PA", "68440000"));
        requisicao.put("id", id + 1000);
        requisicao.put("ativo", false);
        requisicao.put("versaoSessao", 7);

        JsonNode atualizado = objectMapper.readTree(mockMvc.perform(put("/api/beneficiarios/" + id)
                        .header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(requisicao)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));

        assertThat(atualizado.get("id").asLong()).isEqualTo(id);
        assertThat(atualizado.get("ativo").asBoolean()).isTrue();
        assertThat(beneficiarioRepository.findById(id).orElseThrow().isAtivo()).isTrue();
    }

    @Test
    void cadastroAceitaPayloadDoFrontendLegadoComEnderecoParcial() throws Exception {
        JsonNode criado = objectMapper.readTree(respostaCriacao(Map.of(
                "nome", "Entidade Legado",
                "responsavel", "Antonio",
                "telefone", "91988887777",
                "email", "legado@exemplo.com",
                "endereco", Map.of(
                        "bairroComunidade", "Centro",
                        "cidade", "Barcarena",
                        "uf", "PA"),
                "publicoAtendido", new String[]{"SETE_A_QUINZE"},
                "refeicoesOfertadas", new String[]{"JANTAR"})));

        JsonNode endereco = criado.get("endereco");
        assertThat(endereco.get("bairroComunidade").asText()).isEqualTo("Centro");
        assertThat(endereco.get("cidade").asText()).isEqualTo("Barcarena");
        assertThat(endereco.get("uf").asText()).isEqualTo("PA");
        assertThat(endereco.get("logradouro").isNull()).isTrue();
    }

    private void assertContratoBeneficiario(JsonNode beneficiario) {
        assertThat(campos(beneficiario)).containsExactlyInAnyOrder(
                "id", "nome", "responsavel", "email", "telefone",
                "endereco", "publicoAtendido", "refeicoesOfertadas", "ativo");
        assertThat(beneficiario.has("hibernateLazyInitializer")).isFalse();
        assertThat(beneficiario.get("ativo").asBoolean()).isTrue();
        assertThat(beneficiario.get("publicoAtendido")).hasSize(1);
        assertThat(beneficiario.get("publicoAtendido").get(0).asText()).isEqualTo("ZERO_A_SEIS");
        assertThat(beneficiario.get("refeicoesOfertadas")).hasSize(1);
        assertThat(beneficiario.get("refeicoesOfertadas").get(0).asText()).isEqualTo("ALMOCO");
        assertThat(campos(beneficiario.get("endereco"))).containsExactlyInAnyOrder(
                "logradouro", "numero", "complemento", "bairroComunidade", "cidade", "uf", "cep");
    }

    private List<String> campos(JsonNode node) {
        List<String> nomes = new ArrayList<>();
        Iterator<String> iterator = node.fieldNames();
        iterator.forEachRemaining(nomes::add);
        return nomes;
    }

    private String respostaCriacao(Map<String, Object> payload) throws Exception {
        return mockMvc.perform(post("/api/beneficiarios")
                        .header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(payload)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private Map<String, Object> payload(String logradouro, String numero, String complemento,
                                        String bairro, String cidade, String uf, String cep) {
        return Map.of(
                "nome", "Entidade Teste",
                "responsavel", "Maria da Silva",
                "email", "entidade@exemplo.com",
                "telefone", "91999990000",
                "endereco", Map.of(
                        "logradouro", logradouro,
                        "numero", numero,
                        "complemento", complemento,
                        "bairroComunidade", bairro,
                        "cidade", cidade,
                        "uf", uf,
                        "cep", cep),
                "publicoAtendido", new String[]{"ZERO_A_SEIS"},
                "refeicoesOfertadas", new String[]{"ALMOCO"});
    }

    private void assertEndereco(JsonNode beneficiario, String logradouro, String numero, String complemento,
                                String bairro, String cidade, String uf, String cep) {
        JsonNode endereco = beneficiario.get("endereco");
        assertThat(endereco.get("logradouro").asText()).isEqualTo(logradouro);
        assertThat(endereco.get("numero").asText()).isEqualTo(numero);
        assertThat(endereco.get("complemento").asText()).isEqualTo(complemento);
        assertThat(endereco.get("bairroComunidade").asText()).isEqualTo(bairro);
        assertThat(endereco.get("cidade").asText()).isEqualTo(cidade);
        assertThat(endereco.get("uf").asText()).isEqualTo(uf);
        assertThat(endereco.get("cep").asText()).isEqualTo(cep);
    }

    private boolean colunaExiste(String tabela, String coluna) {
        Integer quantidade = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS " +
                        "WHERE TABLE_SCHEMA = 'PUBLIC' AND TABLE_NAME = ? AND COLUMN_NAME = ?",
                Integer.class,
                tabela.toUpperCase(),
                coluna.toUpperCase());
        return quantidade != null && quantidade > 0;
    }

    private String bearer() {
        return "Bearer " + jwtService.gerarToken(
                funcionario.getLogin(), funcionario.getPapel().name(),
                funcionario.getId(), funcionario.getVersaoSessao());
    }

    private String json(Object valor) throws Exception {
        return objectMapper.writeValueAsString(valor);
    }
}
