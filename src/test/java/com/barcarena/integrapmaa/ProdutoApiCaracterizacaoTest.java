package com.barcarena.integrapmaa;

import com.barcarena.integrapmaa.model.Funcionario;
import com.barcarena.integrapmaa.model.enums.Papel;
import com.barcarena.integrapmaa.repository.FuncionarioRepository;
import com.barcarena.integrapmaa.repository.ProdutoRepository;
import com.barcarena.integrapmaa.security.JwtService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:produto-api-caracterizacao;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.abrir-navegador=false",
        "spring.main.headless=true"
})
@AutoConfigureMockMvc
class ProdutoApiCaracterizacaoTest {

    private static final String MENSAGEM_DUPLICADO =
            "Já existe um produto cadastrado com este nome.";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProdutoRepository produtoRepository;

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
        produtoRepository.deleteAll();
        funcionarioRepository.deleteAll();
        funcionario = funcionarioRepository.save(Funcionario.builder()
                .nome("Atendente Produtos")
                .cargo("Atendente")
                .login("atendente.produtos")
                .senha(passwordEncoder.encode("senha123"))
                .papel(Papel.FUNCIONARIO)
                .ativo(true)
                .build());
    }

    @Test
    void cadastroConsideraCapitalizacaoAcentuacaoEEspacosComoMesmoNome() throws Exception {
        JsonNode criado = criar("Cebola");
        assertThat(campos(criado)).containsExactlyInAnyOrder("id", "nome", "precoKg", "ativo");
        assertThat(criado.get("nome").asText()).isEqualTo("Cebola");

        rejeitarCriacao("cebola");
        rejeitarCriacao("CEBOLA");
        rejeitarCriacao(" Cebola ");
        rejeitarCriacao("  Cebola  ");

        JsonNode pimentao = criar("Pimentão");
        assertThat(pimentao.get("nome").asText()).isEqualTo("Pimentão");
        rejeitarCriacao("Pimentao");

        JsonNode cebolaBranca = criar("Cebola branca");
        assertThat(cebolaBranca.get("nome").asText()).isEqualTo("Cebola branca");
        rejeitarCriacao("Cebola  branca");

        assertThat(produtoRepository.count()).isEqualTo(3);
    }

    @Test
    void cadastroPermiteNomesSemelhantesMasDiferentes() throws Exception {
        criar("Cebola branca");
        criar("Cebola roxa");
        criar("Tomate");
        criar("Tomate cereja");

        assertThat(produtoRepository.count()).isEqualTo(4);
    }

    @Test
    void edicaoDoProprioRegistroEeAceitaMesmoComVariacaoDeCaptura() throws Exception {
        long id = criar("Cebola").get("id").asLong();

        JsonNode atualizado = mockMvc.perform(put("/api/produtos/" + id)
                        .header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nome", "CEBOLA", "precoKg", 7.5))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)
                .transform(this::ler);

        assertThat(atualizado.get("id").asLong()).isEqualTo(id);
        assertThat(atualizado.get("nome").asText()).isEqualTo("CEBOLA");

        mockMvc.perform(put("/api/produtos/" + id)
                        .header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nome", " Cebola ", "precoKg", 8.0))))
                .andExpect(status().isOk());

        assertThat(produtoRepository.count()).isEqualTo(1);
    }

    @Test
    void edicaoParaNomeEquivalenteDeOutroProdutoEeRejeitada() throws Exception {
        criar("Cebola branca");
        long idRoxa = criar("Cebola roxa").get("id").asLong();

        mockMvc.perform(put("/api/produtos/" + idRoxa)
                        .header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nome", "cebola  BRANCA", "precoKg", 9.0))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value(MENSAGEM_DUPLICADO));

        assertThat(produtoRepository.findById(idRoxa).orElseThrow().getNome())
                .isEqualTo("Cebola roxa");
    }

    @Test
    void produtoInativoContinuaBloqueandoCadastroComNomeEquivalente() throws Exception {
        long id = criar("Pimentão").get("id").asLong();

        mockMvc.perform(delete("/api/produtos/" + id)
                        .header("Authorization", bearer()))
                .andExpect(status().isNoContent());

        rejeitarCriacao("pimentao");
        rejeitarCriacao("PIMENTAO");

        assertThat(produtoRepository.count()).isEqualTo(1);
        assertThat(produtoRepository.findById(id).orElseThrow().isAtivo()).isFalse();
    }

    @Test
    void bancoGaranteUnicidadeDoNomeNormalizado() {
        assertThat(colunaExiste("produtos", "nome_normalizado")).isTrue();

        jdbcTemplate.update(
                "INSERT INTO produtos (nome, preco_kg, ativo, nome_normalizado) VALUES (?, ?, ?, ?)",
                "Cebola", 5.0, true, "cebola");

        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO produtos (nome, preco_kg, ativo, nome_normalizado) VALUES (?, ?, ?, ?)",
                "CEBOLA", 6.0, true, "cebola"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void cadastroPreservaNomeOriginalInformado() throws Exception {
        JsonNode criado = criar("  Cebola   Branca  ");
        assertThat(criado.get("nome").asText()).isEqualTo("  Cebola   Branca  ");
    }

    @Test
    void persistenciaPreencheENormalizaNomeNormalizado() throws Exception {
        long id = criar("  Abóbora  ").get("id").asLong();
        assertThat(produtoRepository.findById(id).orElseThrow().getNomeNormalizado())
                .isEqualTo("abobora");

        mockMvc.perform(put("/api/produtos/" + id)
                        .header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nome", "Açúcar", "precoKg", 7.5))))
                .andExpect(status().isOk());

        assertThat(produtoRepository.findById(id).orElseThrow().getNomeNormalizado())
                .isEqualTo("acucar");

        var direto = produtoRepository.saveAndFlush(
                com.barcarena.integrapmaa.model.Produto.builder()
                        .nome("Pimentão")
                        .precoKg(java.math.BigDecimal.valueOf(4.0))
                        .ativo(true)
                        .build());
        assertThat(produtoRepository.findById(direto.getId()).orElseThrow().getNomeNormalizado())
                .isEqualTo("pimentao");
    }

    @Test
    void buscaPorNomeIgnoraAcentosECaixa() throws Exception {
        criar("Abóbora");
        criar("Açúcar");
        criar("Maçã");
        criar("Pimentão");
        criar("Cebola Branca");
        criar("Tomate");

        assertThat(nomes(listar("abobora"))).containsExactly("Abóbora");
        assertThat(nomes(listar("Abóbora"))).containsExactly("Abóbora");
        assertThat(nomes(listar("ACUCAR"))).containsExactly("Açúcar");
        assertThat(nomes(listar("maca"))).containsExactly("Maçã");
        assertThat(nomes(listar("pimentao"))).containsExactly("Pimentão");
        assertThat(nomes(listar("cebola"))).containsExactly("Cebola Branca");
        assertThat(nomes(listar("CEBOLA"))).containsExactly("Cebola Branca");
        assertThat(nomes(listar("cebola branca"))).containsExactly("Cebola Branca");
    }

    @Test
    void buscaPorNomeParcialPreservaOrdenacaoENomesOriginais() throws Exception {
        criar("Abóbora");
        criar("Cebola Branca");
        criar("Laranja");
        criar("Limão");

        assertThat(nomes(listar("abo"))).containsExactly("Abóbora");
        assertThat(nomes(listar("bora"))).containsExactly("Abóbora");
        assertThat(nomes(listar(""))).containsExactly("Abóbora", "Cebola Branca", "Laranja", "Limão");
        assertThat(nomes(listar("inexistente"))).isEmpty();
    }

    private JsonNode listar(String q) throws Exception {
        var requisicao = get("/api/produtos").header("Authorization", bearer());
        if (q != null && !q.isEmpty()) {
            requisicao = requisicao.param("q", q);
        }
        String resposta = mockMvc.perform(requisicao)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return ler(resposta);
    }

    private List<String> nomes(JsonNode lista) {
        List<String> nomes = new ArrayList<>();
        lista.forEach(item -> nomes.add(item.get("nome").asText()));
        return nomes;
    }

    private JsonNode criar(String nome) throws Exception {
        return ler(mockMvc.perform(post("/api/produtos")
                        .header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nome", nome, "precoKg", 5.25))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private void rejeitarCriacao(String nome) throws Exception {
        mockMvc.perform(post("/api/produtos")
                        .header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nome", nome, "precoKg", 5.25))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value(MENSAGEM_DUPLICADO));
    }

    private JsonNode ler(String corpo) {
        try {
            return objectMapper.readTree(corpo);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private List<String> campos(JsonNode node) {
        List<String> nomes = new ArrayList<>();
        Iterator<String> iterator = node.fieldNames();
        iterator.forEachRemaining(nomes::add);
        return nomes;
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
