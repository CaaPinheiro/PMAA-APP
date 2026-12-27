package com.barcarena.integrapmaa;

import com.barcarena.integrapmaa.model.Agricultor;
import com.barcarena.integrapmaa.model.EntregaAgricultor;
import com.barcarena.integrapmaa.model.Funcionario;
import com.barcarena.integrapmaa.model.Produto;
import com.barcarena.integrapmaa.model.enums.Papel;
import com.barcarena.integrapmaa.repository.AgricultorRepository;
import com.barcarena.integrapmaa.repository.EntregaAgricultorRepository;
import com.barcarena.integrapmaa.repository.FuncionarioRepository;
import com.barcarena.integrapmaa.repository.ProdutoRepository;
import com.barcarena.integrapmaa.security.JwtService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:agricultor-api-caracterizacao;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.abrir-navegador=false",
        "spring.main.headless=true"
})
@AutoConfigureMockMvc
class AgricultorApiCaracterizacaoTest {

    private static final String URL = "/api/agricultores";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AgricultorRepository agricultorRepository;

    @Autowired
    private EntregaAgricultorRepository entregaAgricultorRepository;

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private FuncionarioRepository funcionarioRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private Funcionario funcionario;
    private Funcionario administrador;
    private Produto macaxeira;
    private Produto banana;

    @BeforeEach
    void prepararCenario() {
        entregaAgricultorRepository.deleteAll();
        agricultorRepository.deleteAll();
        produtoRepository.deleteAll();
        funcionarioRepository.deleteAll();
        administrador = funcionarioRepository.save(Funcionario.builder()
                .nome("Admin Agricultores").cargo("Administrador").login("admin.agricultores")
                .senha(passwordEncoder.encode("senha123")).papel(Papel.ADMINISTRADOR).ativo(true).build());
        funcionario = funcionarioRepository.save(Funcionario.builder()
                .nome("Atendente Agricultores").cargo("Atendente").login("atendente.agricultores")
                .senha(passwordEncoder.encode("senha123")).papel(Papel.FUNCIONARIO).ativo(true).build());
        macaxeira = produtoRepository.save(Produto.builder().nome("Macaxeira").precoKg(BigDecimal.valueOf(4.5)).ativo(true).build());
        banana = produtoRepository.save(Produto.builder().nome("Banana").precoKg(BigDecimal.valueOf(3.2)).ativo(true).build());
    }

    private Map<String, Object> corpoAgricultor(String nome, String cpf, String numeroDap) {
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("nome", nome);
        corpo.put("cpf", cpf);
        corpo.put("numeroDap", numeroDap);
        corpo.put("validadeDap", "2030-12-31");
        corpo.put("email", "agricultor@exemplo.com");
        corpo.put("telefone", "91999990000");
        corpo.put("observacoes", "Cadastro de teste");
        corpo.put("endereco", Map.of("cidade", "Barcarena", "uf", "PA"));
        return corpo;
    }

    private Map<String, Object> comProdutos(Map<String, Object> corpo, Long... ids) {
        List<Map<String, Object>> produtos = new ArrayList<>();
        for (Long id : ids) {
            produtos.add(Map.of("id", id));
        }
        corpo.put("produtosFornecidos", produtos);
        return corpo;
    }

    private Map<String, Object> comProdutosRemovidos(Map<String, Object> corpo, Long... ids) {
        corpo.put("produtosRemovidos", new ArrayList<>(List.of(ids)));
        return corpo;
    }

    private JsonNode cadastrarComSucesso(Map<String, Object> corpo) throws Exception {
        String resposta = mockMvc.perform(post(URL)
                        .header("Authorization", bearer(funcionario))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(corpo)))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return objectMapper.readTree(resposta);
    }

    private JsonNode editarComSucesso(long id, Map<String, Object> corpo) throws Exception {
        String resposta = mockMvc.perform(put(URL + "/" + id)
                        .header("Authorization", bearer(funcionario))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(corpo)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return objectMapper.readTree(resposta);
    }

    private ResultActions excluir(long id) throws Exception {
        return mockMvc.perform(delete(URL + "/" + id).header("Authorization", bearer(funcionario)));
    }

    private void excluirComSucesso(long id) throws Exception {
        excluir(id).andExpect(status().isNoContent());
    }

    private void desativarProduto(long produtoId) throws Exception {
        mockMvc.perform(delete("/api/produtos/" + produtoId).header("Authorization", bearer(funcionario)))
                .andExpect(status().isNoContent());
    }

    private JsonNode getJson(String url) throws Exception {
        String resposta = mockMvc.perform(get(url).header("Authorization", bearer(funcionario)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return objectMapper.readTree(resposta);
    }

    private List<String> nomesDaPagina(JsonNode pagina) {
        List<String> nomes = new ArrayList<>();
        pagina.get("content").forEach(item -> nomes.add(item.get("nome").asText()));
        return nomes;
    }

    private List<Long> produtoIds(JsonNode agricultor) {
        List<Long> ids = new ArrayList<>();
        agricultor.get("produtosFornecidos").forEach(item -> ids.add(item.get("id").asLong()));
        return ids;
    }

    private List<Long> produtoIdsFromEntity(Agricultor agricultor) {
        List<Long> ids = new ArrayList<>();
        agricultor.getProdutosFornecidos().forEach(produto -> ids.add(produto.getId()));
        return ids;
    }

    private String json(Object corpo) throws Exception {
        return objectMapper.writeValueAsString(corpo);
    }

    private String bearer(Funcionario dono) {
        return "Bearer " + jwtService.gerarToken(
                dono.getLogin(), dono.getPapel().name(), dono.getId(), dono.getVersaoSessao());
    }

    @Nested
    @DisplayName("Cadastro de agricultor")
    class Cadastro {

        @Test
        @DisplayName("cadastro valido retorna 201 com id gerado e ativo = true")
        void cadastroValidoRetorna201() throws Exception {
            JsonNode criado = cadastrarComSucesso(corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"));
            assertThat(criado.get("id").asLong()).isPositive();
            assertThat(criado.get("nome").asText()).isEqualTo("Maria da Silva");
            assertThat(criado.get("cpf").asText()).isEqualTo("11122233396");
            assertThat(criado.get("numeroDap").asText()).isEqualTo("DAP-1");
            assertThat(criado.get("ativo").asBoolean()).isTrue();
            assertThat(criado.get("dapVencida").asBoolean()).isFalse();
            assertThat(criado.get("produtosFornecidos").isArray()).isTrue();
            assertThat(criado.get("produtosFornecidos")).isEmpty();
        }

        @Test
        @DisplayName("cadastro sem nome, cpf e numeroDap retorna 400 com as tres mensagens")
        void cadastroSemCamposObrigatoriosRetorna400() throws Exception {
            Map<String, Object> corpo = corpoAgricultor("Maria da Silva", "11122233396", "DAP-1");
            corpo.remove("nome");
            corpo.remove("cpf");
            corpo.remove("numeroDap");
            mockMvc.perform(post(URL).header("Authorization", bearer(funcionario))
                            .contentType(MediaType.APPLICATION_JSON).content(json(corpo)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.mensagem", Matchers.containsString("Nome e obrigatorio")))
                    .andExpect(jsonPath("$.mensagem", Matchers.containsString("CPF e obrigatorio")))
                    .andExpect(jsonPath("$.mensagem", Matchers.containsString("Numero da DAP e obrigatorio")));
            assertThat(agricultorRepository.count()).isZero();
        }

        @Test
        @DisplayName("cadastro sem o campo validadeDap retorna 400 de validacao")
        void cadastroSemValidadeDapRetorna400() throws Exception {
            Map<String, Object> corpo = corpoAgricultor("Maria da Silva", "11122233396", "DAP-1");
            corpo.remove("validadeDap");
            mockMvc.perform(post(URL).header("Authorization", bearer(funcionario))
                            .contentType(MediaType.APPLICATION_JSON).content(json(corpo)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.mensagem", Matchers.containsString("Validade da DAP e obrigatoria")));
            assertThat(agricultorRepository.count()).isZero();
        }

        @Test
        @DisplayName("cadastro com validadeDap nula retorna 400 de validacao")
        void cadastroComValidadeDapNulaRetorna400() throws Exception {
            Map<String, Object> corpo = corpoAgricultor("Maria da Silva", "11122233396", "DAP-1");
            corpo.put("validadeDap", null);
            mockMvc.perform(post(URL).header("Authorization", bearer(funcionario))
                            .contentType(MediaType.APPLICATION_JSON).content(json(corpo)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.mensagem", Matchers.containsString("Validade da DAP e obrigatoria")));
            assertThat(agricultorRepository.count()).isZero();
        }

        @Test
        @DisplayName("cadastro com validadeDap preenchida funciona normalmente")
        void cadastroComValidadeDapValidaFunciona() throws Exception {
            Map<String, Object> corpo = corpoAgricultor("Maria da Silva", "11122233396", "DAP-1");
            corpo.put("validadeDap", "2027-05-10");
            JsonNode criado = cadastrarComSucesso(corpo);
            assertThat(criado.get("validadeDap").asText()).isEqualTo("2027-05-10");
            assertThat(criado.get("dapVencida").asBoolean()).isFalse();
        }

        @Test
        @DisplayName("cadastro com CPF duplicado retorna 400")
        void cadastroComCpfDuplicadoRetorna400() throws Exception {
            cadastrarComSucesso(corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"));
            mockMvc.perform(post(URL).header("Authorization", bearer(funcionario))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(corpoAgricultor("Outra Pessoa", "11122233396", "DAP-2"))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.mensagem").value("Ja existe um agricultor cadastrado com o CPF 11122233396"));
            assertThat(agricultorRepository.count()).isEqualTo(1L);
        }

        @Test
        @DisplayName("cadastro com numero de DAP duplicado retorna 400")
        void cadastroComNumeroDapDuplicadoRetorna400() throws Exception {
            cadastrarComSucesso(corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"));
            mockMvc.perform(post(URL).header("Authorization", bearer(funcionario))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(corpoAgricultor("Outra Pessoa", "99988877766", "DAP-1"))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.mensagem").value("Ja existe um agricultor com a DAP DAP-1"));
            assertThat(agricultorRepository.count()).isEqualTo(1L);
        }

        @Test
        @DisplayName("cadastro com CPF mascarado grava somente os 11 digitos")
        void cadastroComCpfMascaradoGravaSomenteDigitos() throws Exception {
            JsonNode criado = cadastrarComSucesso(corpoAgricultor("Maria da Silva", "680.486.452-24", "DAP-1"));
            assertThat(criado.get("cpf").asText()).isEqualTo("68048645224");
            assertThat(agricultorRepository.findByCpf("68048645224")).isPresent();
            assertThat(agricultorRepository.findByCpf("680.486.452-24")).isEmpty();
        }

        @Test
        @DisplayName("cadastro com CPF sem mascara preserva os 11 digitos")
        void cadastroComCpfSemMascaraPreservaDigitos() throws Exception {
            JsonNode criado = cadastrarComSucesso(corpoAgricultor("Maria da Silva", "68048645224", "DAP-1"));
            assertThat(criado.get("cpf").asText()).isEqualTo("68048645224");
            assertThat(agricultorRepository.findByCpf("68048645224")).isPresent();
        }

        @Test
        @DisplayName("cadastro com CPF iniciado por zero preserva os zeros a esquerda")
        void cadastroComZerosALeadadosPreservaZeros() throws Exception {
            JsonNode criado = cadastrarComSucesso(corpoAgricultor("Jose Souza", "01234567890", "DAP-1"));
            assertThat(criado.get("cpf").asText()).isEqualTo("01234567890");
            assertThat(agricultorRepository.findByCpf("01234567890")).isPresent();
        }

        @Test
        @DisplayName("CPF mascarado iniciado por zero e normalizado preservando os zeros")
        void cadastroComCpfMascaradoComZerosALeadados() throws Exception {
            JsonNode criado = cadastrarComSucesso(corpoAgricultor("Jose Souza", "000.123.456-78", "DAP-1"));
            assertThat(criado.get("cpf").asText()).isEqualTo("00012345678");
        }

        @Test
        @DisplayName("cadastro com CPF de 10 digitos retorna 400")
        void cadastroComCpfDeDezDigitosRetorna400() throws Exception {
            mockMvc.perform(post(URL).header("Authorization", bearer(funcionario))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(corpoAgricultor("Jose Souza", "1234567890", "DAP-1"))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.mensagem", Matchers.containsString("CPF invalido: deve conter exatamente 11 digitos")));
            assertThat(agricultorRepository.count()).isZero();
        }

        @Test
        @DisplayName("cadastro com CPF de 12 digitos retorna 400")
        void cadastroComCpfDeDozeDigitosRetorna400() throws Exception {
            mockMvc.perform(post(URL).header("Authorization", bearer(funcionario))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(corpoAgricultor("Jose Souza", "123456789012", "DAP-1"))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.mensagem", Matchers.containsString("CPF invalido: deve conter exatamente 11 digitos")));
            assertThat(agricultorRepository.count()).isZero();
        }

        @Test
        @DisplayName("cadastro com CPF vazio retorna 400")
        void cadastroComCpfVazioRetorna400() throws Exception {
            mockMvc.perform(post(URL).header("Authorization", bearer(funcionario))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(corpoAgricultor("Jose Souza", "", "DAP-1"))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.mensagem", Matchers.containsString("CPF e obrigatorio")));
            assertThat(agricultorRepository.count()).isZero();
        }

        @Test
        @DisplayName("cadastro com CPF de apenas caracteres nao numericos retorna 400")
        void cadastroComCpfApenasNaoNumericoRetorna400() throws Exception {
            mockMvc.perform(post(URL).header("Authorization", bearer(funcionario))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(corpoAgricultor("Jose Souza", "abc.def.ghi-jk", "DAP-1"))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.mensagem", Matchers.containsString("CPF invalido: deve conter exatamente 11 digitos")));
            assertThat(agricultorRepository.count()).isZero();
        }

        @Test
        @DisplayName("CPF de 11 digitos com verificadores invalidos e aceito")
        void cadastroComDigitosVerificadoresInvalidosAceita() throws Exception {
            JsonNode criado = cadastrarComSucesso(corpoAgricultor("Jose Souza", "11111111111", "DAP-1"));
            assertThat(criado.get("cpf").asText()).isEqualTo("11111111111");
        }

        @Test
        @DisplayName("cadastro sem mascara seguido do mesmo CPF mascarado retorna 400")
        void cpfSemMascaraDepoisMascaradoRetorna400() throws Exception {
            cadastrarComSucesso(corpoAgricultor("Maria da Silva", "68048645224", "DAP-1"));
            mockMvc.perform(post(URL).header("Authorization", bearer(funcionario))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(corpoAgricultor("Maria da Silva", "680.486.452-24", "DAP-2"))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Ja existe um agricultor cadastrado com o CPF 68048645224"));
            assertThat(agricultorRepository.count()).isEqualTo(1L);
        }

        @Test
        @DisplayName("cadastro mascarado seguido do mesmo CPF sem mascara retorna 400")
        void cpfMascaradoDepoisSemMascaraRetorna400() throws Exception {
            cadastrarComSucesso(corpoAgricultor("Maria da Silva", "680.486.452-24", "DAP-1"));
            mockMvc.perform(post(URL).header("Authorization", bearer(funcionario))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(corpoAgricultor("Maria da Silva", "68048645224", "DAP-2"))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Ja existe um agricultor cadastrado com o CPF 68048645224"));
            assertThat(agricultorRepository.count()).isEqualTo(1L);
        }
    }

    @Nested
    @DisplayName("E-mail e telefone")
    class Contato {

        @Test
        @DisplayName("e-mail vazio e aceito")
        void emailVazioEhAceito() throws Exception {
            Map<String, Object> corpo = corpoAgricultor("Maria da Silva", "11122233396", "DAP-1");
            corpo.put("email", "");
            JsonNode criado = cadastrarComSucesso(corpo);
            assertThat(criado.get("email").asText()).isEmpty();
        }

        @Test
        @DisplayName("e-mail nulo ou ausente e aceito")
        void emailNuloEhAceito() throws Exception {
            Map<String, Object> corpo = corpoAgricultor("Maria da Silva", "11122233396", "DAP-1");
            corpo.put("email", null);
            JsonNode comNulo = cadastrarComSucesso(corpo);
            assertThat(comNulo.get("email").isNull()).isTrue();

            Map<String, Object> semCampo = corpoAgricultor("Jose Souza", "99988877766", "DAP-2");
            semCampo.remove("email");
            JsonNode semEmail = cadastrarComSucesso(semCampo);
            assertThat(semEmail.get("email").isNull()).isTrue();
        }

        @Test
        @DisplayName("e-mail valido e aceito")
        void emailValidoEhAceito() throws Exception {
            Map<String, Object> corpo = corpoAgricultor("Maria da Silva", "11122233396", "DAP-1");
            corpo.put("email", "maria.silva@exemplo.com.br");
            JsonNode criado = cadastrarComSucesso(corpo);
            assertThat(criado.get("email").asText()).isEqualTo("maria.silva@exemplo.com.br");
        }

        @Test
        @DisplayName("e-mail invalido retorna 400")
        void emailInvalidoRetorna400() throws Exception {
            Map<String, Object> corpo = corpoAgricultor("Maria da Silva", "11122233396", "DAP-1");
            corpo.put("email", "sem-arroba.exemplo.com");
            mockMvc.perform(post(URL).header("Authorization", bearer(funcionario))
                            .contentType(MediaType.APPLICATION_JSON).content(json(corpo)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.mensagem", Matchers.containsString("E-mail invalido")));
            assertThat(agricultorRepository.count()).isZero();
        }

        @Test
        @DisplayName("e-mail acima do limite da tela (120) retorna 400")
        void emailAcimaDoLimiteRetorna400() throws Exception {
            Map<String, Object> corpo = corpoAgricultor("Maria da Silva", "11122233396", "DAP-1");
            corpo.put("email", "a".repeat(110) + "@exemplo.com");
            mockMvc.perform(post(URL).header("Authorization", bearer(funcionario))
                            .contentType(MediaType.APPLICATION_JSON).content(json(corpo)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem", Matchers.containsString("E-mail deve ter no maximo 120 caracteres")));
        }

        @Test
        @DisplayName("telefone vazio ou nulo e aceito")
        void telefoneVazioOuNuloEhAceito() throws Exception {
            Map<String, Object> vazio = corpoAgricultor("Maria da Silva", "11122233396", "DAP-1");
            vazio.put("telefone", "");
            assertThat(cadastrarComSucesso(vazio).get("telefone").asText()).isEmpty();

            Map<String, Object> nulo = corpoAgricultor("Jose Souza", "99988877766", "DAP-2");
            nulo.put("telefone", null);
            assertThat(cadastrarComSucesso(nulo).get("telefone").isNull()).isTrue();
        }

        @Test
        @DisplayName("telefone dentro do limite de 11 caracteres e aceito")
        void telefoneDentroDoLimiteEhAceito() throws Exception {
            Map<String, Object> corpo = corpoAgricultor("Maria da Silva", "11122233396", "DAP-1");
            corpo.put("telefone", "91988887777");
            JsonNode criado = cadastrarComSucesso(corpo);
            assertThat(criado.get("telefone").asText()).isEqualTo("91988887777");
        }

        @Test
        @DisplayName("telefone acima do limite de 11 caracteres retorna 400")
        void telefoneAcimaDoLimiteRetorna400() throws Exception {
            Map<String, Object> corpo = corpoAgricultor("Maria da Silva", "11122233396", "DAP-1");
            corpo.put("telefone", "9".repeat(12));
            mockMvc.perform(post(URL).header("Authorization", bearer(funcionario))
                            .contentType(MediaType.APPLICATION_JSON).content(json(corpo)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.mensagem", Matchers.containsString("Telefone deve ter no maximo 11 caracteres")));
            assertThat(agricultorRepository.count()).isZero();
        }
    }

    @Nested
    @DisplayName("Consulta de agricultores")
    class Consulta {

        @Test
        @DisplayName("listagem retorna apenas agricultores ativos")
        void listagemRetornaSomenteAtivos() throws Exception {
            cadastrarComSucesso(corpoAgricultor("Ativo Um", "11122233396", "DAP-1"));
            cadastrarComSucesso(corpoAgricultor("Ativo Dois", "99988877766", "DAP-2"));
            long inativo = cadastrarComSucesso(corpoAgricultor("Inativo Tres", "55544433322", "DAP-3")).get("id").asLong();
            excluirComSucesso(inativo);

            JsonNode lista = getJson(URL);

            assertThat(nomesDaPagina(lista)).containsExactly("Ativo Dois", "Ativo Um");
        }

        @Test
        @DisplayName("listagem e ordenada por nome em ordem ascendente")
        void listagemOrdenadaPorNome() throws Exception {
            cadastrarComSucesso(corpoAgricultor("Zeca", "11122233396", "DAP-1"));
            cadastrarComSucesso(corpoAgricultor("Ana", "99988877766", "DAP-2"));
            cadastrarComSucesso(corpoAgricultor("Bruno", "55544433322", "DAP-3"));

            JsonNode lista = getJson(URL);

            assertThat(nomesDaPagina(lista)).containsExactly("Ana", "Bruno", "Zeca");
        }

        @Test
        @DisplayName("busca por id existente retorna 200 com o agricultor")
        void buscaPorIdExistenteRetorna200() throws Exception {
            long id = cadastrarComSucesso(corpoAgricultor("Maria da Silva", "11122233396", "DAP-1")).get("id").asLong();

            JsonNode encontrado = getJson(URL + "/" + id);

            assertThat(encontrado.get("id").asLong()).isEqualTo(id);
            assertThat(encontrado.get("nome").asText()).isEqualTo("Maria da Silva");
        }

        @Test
        @DisplayName("busca por id inexistente retorna 404 com mensagem")
        void buscaPorIdInexistenteRetorna404() throws Exception {
            mockMvc.perform(get(URL + "/999999").header("Authorization", bearer(funcionario)))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.status").value(404))
                    .andExpect(jsonPath("$.mensagem").value("Agricultor nao encontrado: 999999"));
        }

        @Test
        @DisplayName("consulta por id de agricultor inativo continua retornando 200")
        void consultaPorIdDeInativoRetorna200() throws Exception {
            long id = cadastrarComSucesso(corpoAgricultor("Inativo Tres", "55544433322", "DAP-3")).get("id").asLong();
            excluirComSucesso(id);

            JsonNode encontrado = getJson(URL + "/" + id);

            assertThat(encontrado.get("id").asLong()).isEqualTo(id);
            assertThat(encontrado.get("ativo").asBoolean()).isFalse();
        }

        @Test
        @DisplayName("consulta nao reativa agricultor inativo")
        void consultaNaoReativaAgricultor() throws Exception {
            long id = cadastrarComSucesso(corpoAgricultor("Inativo Tres", "55544433322", "DAP-3")).get("id").asLong();
            excluirComSucesso(id);

            getJson(URL + "/" + id);
            getJson(URL);

            assertThat(agricultorRepository.findById(id).orElseThrow().isAtivo()).isFalse();
            assertThat(getJson(URL).get("content")).isEmpty();
        }
    }

    @Nested
    @DisplayName("Edicao de agricultor")
    class Edicao {

        @Test
        @DisplayName("edicao altera os dados cadastrais")
        void edicaoAlteraDadosCadastrais() throws Exception {
            long id = cadastrarComSucesso(corpoAgricultor("Maria da Silva", "11122233396", "DAP-1")).get("id").asLong();
            Map<String, Object> corpo = corpoAgricultor("Maria Souza", "11122233396", "DAP-1");
            corpo.put("email", "novo@exemplo.com");
            corpo.put("telefone", "91988887777");
            corpo.put("observacoes", "Atualizado");
            corpo.put("endereco", Map.of(
                    "logradouro", "Rua Nova",
                    "numero", "25",
                    "complemento", "Casa 2",
                    "bairroComunidade", "Centro",
                    "cidade", "Abaetetuba",
                    "uf", "PA",
                    "cep", "68440000"));

            JsonNode atualizado = editarComSucesso(id, corpo);

            assertThat(atualizado.get("nome").asText()).isEqualTo("Maria Souza");
            assertThat(atualizado.get("email").asText()).isEqualTo("novo@exemplo.com");
            assertThat(atualizado.get("telefone").asText()).isEqualTo("91988887777");
            assertThat(atualizado.get("observacoes").asText()).isEqualTo("Atualizado");
            assertThat(atualizado.get("endereco").get("logradouro").asText()).isEqualTo("Rua Nova");
            assertThat(atualizado.get("endereco").get("numero").asText()).isEqualTo("25");
            assertThat(atualizado.get("endereco").get("complemento").asText()).isEqualTo("Casa 2");
            assertThat(atualizado.get("endereco").get("bairroComunidade").asText()).isEqualTo("Centro");
            assertThat(atualizado.get("endereco").get("cidade").asText()).isEqualTo("Abaetetuba");
            assertThat(atualizado.get("endereco").get("uf").asText()).isEqualTo("PA");
            assertThat(atualizado.get("endereco").get("cep").asText()).isEqualTo("68440000");
            assertThat(getJson(URL + "/" + id).get("endereco").get("bairroComunidade").asText()).isEqualTo("Centro");
        }

        @Test
        @DisplayName("edicao ignora o CPF enviado e preserva o original")
        void edicaoIgnoraAlteracaoDeCpf() throws Exception {
            long id = cadastrarComSucesso(corpoAgricultor("Maria da Silva", "11122233396", "DAP-1")).get("id").asLong();

            JsonNode atualizado = editarComSucesso(id, corpoAgricultor("Maria da Silva", "99999999999", "DAP-1"));

            assertThat(atualizado.get("cpf").asText()).isEqualTo("11122233396");
        }

        @Test
        @DisplayName("edicao dos demais dados preserva o CPF normalizado")
        void edicaoPreservaCpfNormalizado() throws Exception {
            long id = cadastrarComSucesso(corpoAgricultor("Maria da Silva", "680.486.452-24", "DAP-1")).get("id").asLong();

            JsonNode atualizado = editarComSucesso(id, corpoAgricultor("Maria Souza", "000.000.000-00", "DAP-1"));

            assertThat(atualizado.get("cpf").asText()).isEqualTo("68048645224");
            assertThat(agricultorRepository.findByCpf("68048645224")).isPresent();
        }

        @Test
        @DisplayName("edicao altera o numero da DAP")
        void edicaoAlteraNumeroDap() throws Exception {
            long id = cadastrarComSucesso(corpoAgricultor("Maria da Silva", "11122233396", "DAP-1")).get("id").asLong();

            JsonNode atualizado = editarComSucesso(id, corpoAgricultor("Maria da Silva", "11122233396", "DAP-9"));

            assertThat(atualizado.get("numeroDap").asText()).isEqualTo("DAP-9");
        }

        @Test
        @DisplayName("edicao mantendo o proprio numero da DAP e permitida")
        void edicaoMantendoProprioDapEhPermitida() throws Exception {
            long id = cadastrarComSucesso(corpoAgricultor("Maria da Silva", "11122233396", "DAP-1")).get("id").asLong();

            JsonNode atualizado = editarComSucesso(id, corpoAgricultor("Maria Souza", "11122233396", "DAP-1"));

            assertThat(atualizado.get("nome").asText()).isEqualTo("Maria Souza");
            assertThat(atualizado.get("numeroDap").asText()).isEqualTo("DAP-1");
        }

        @Test
        @DisplayName("edicao com DAP de outro agricultor retorna 400 de regra de negocio")
        void edicaoComDapDeOutroAgricultorRetorna400() throws Exception {
            cadastrarComSucesso(corpoAgricultor("Primeiro", "11122233396", "DAP-1"));
            long segundo = cadastrarComSucesso(corpoAgricultor("Segundo", "99988877766", "DAP-2")).get("id").asLong();

            mockMvc.perform(put(URL + "/" + segundo).header("Authorization", bearer(funcionario))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(corpoAgricultor("Segundo", "99988877766", "DAP-1"))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.mensagem").value("Ja existe um agricultor com a DAP DAP-1"));

            JsonNode preservado = getJson(URL + "/" + segundo);
            assertThat(preservado.get("numeroDap").asText()).isEqualTo("DAP-2");
        }

        @Test
        @DisplayName("edicao invalida por DAP duplicada nao altera os dados existentes")
        void edicaoInvalidaPorDapNaoAlteraDados() throws Exception {
            cadastrarComSucesso(corpoAgricultor("Primeiro", "11122233396", "DAP-1"));
            long segundo = cadastrarComSucesso(corpoAgricultor("Segundo", "99988877766", "DAP-2")).get("id").asLong();

            mockMvc.perform(put(URL + "/" + segundo).header("Authorization", bearer(funcionario))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(corpoAgricultor("Nome Alterado", "99988877766", "DAP-1"))))
                    .andExpect(status().isBadRequest());

            JsonNode preservado = getJson(URL + "/" + segundo);
            assertThat(preservado.get("nome").asText()).isEqualTo("Segundo");
            assertThat(preservado.get("numeroDap").asText()).isEqualTo("DAP-2");
        }

        @Test
        @DisplayName("edicao mantendo os produtos vinculados preserva os vinculos")
        void edicaoMantendoProdutosPreservaVinculos() throws Exception {
            Map<String, Object> corpo = comProdutos(corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira.getId());
            long id = cadastrarComSucesso(corpo).get("id").asLong();

            JsonNode atualizado = editarComSucesso(id,
                    comProdutos(corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira.getId()));

            assertThat(produtoIds(atualizado)).containsExactly(macaxeira.getId());
        }

        @Test
        @DisplayName("edicao remove um produto ativo quando ele nao e reenviado")
        void edicaoRemoveProdutoNaoReenviado() throws Exception {
            long id = cadastrarComSucesso(comProdutos(corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"),
                    macaxeira.getId(), banana.getId())).get("id").asLong();

            JsonNode atualizado = editarComSucesso(id,
                    comProdutos(corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira.getId()));

            assertThat(produtoIds(atualizado)).containsExactly(macaxeira.getId());
        }

        @Test
        @DisplayName("edicao sem o campo produtosFornecidos remove os vinculos ativos")
        void edicaoSemCampoProdutosLimpaVinculos() throws Exception {
            long id = cadastrarComSucesso(comProdutos(corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"),
                    macaxeira.getId())).get("id").asLong();

            JsonNode atualizado = editarComSucesso(id, corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"));

            assertThat(atualizado.get("produtosFornecidos")).isEmpty();
        }

        @Test
        @DisplayName("edicao com produtosFornecidos nulo remove os vinculos ativos")
        void edicaoComProdutosNuloLimpaVinculos() throws Exception {
            long id = cadastrarComSucesso(comProdutos(corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"),
                    macaxeira.getId())).get("id").asLong();
            Map<String, Object> corpo = corpoAgricultor("Maria da Silva", "11122233396", "DAP-1");
            corpo.put("produtosFornecidos", null);

            JsonNode atualizado = editarComSucesso(id, corpo);

            assertThat(atualizado.get("produtosFornecidos")).isEmpty();
        }

        @Test
        @DisplayName("edicao de agricultor inexistente retorna 404")
        void edicaoDeInexistenteRetorna404() throws Exception {
            mockMvc.perform(put(URL + "/999999").header("Authorization", bearer(funcionario))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(corpoAgricultor("Maria", "11122233396", "DAP-1"))))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("Exclusao de agricultor")
    class Exclusao {

        @Test
        @DisplayName("exclusao logica retorna 204 e marca ativo = false")
        void exclusaoLogicaRetorna204() throws Exception {
            long id = cadastrarComSucesso(corpoAgricultor("Maria da Silva", "11122233396", "DAP-1")).get("id").asLong();

            excluirComSucesso(id);

            Agricultor persistido = agricultorRepository.findById(id).orElseThrow();
            assertThat(persistido.isAtivo()).isFalse();
        }

        @Test
        @DisplayName("agricultor excluido nao aparece na listagem de ativos")
        void agricultorExcluidoSomeDaListagem() throws Exception {
            long id = cadastrarComSucesso(corpoAgricultor("Maria da Silva", "11122233396", "DAP-1")).get("id").asLong();

            excluirComSucesso(id);

            assertThat(getJson(URL).get("content")).isEmpty();
        }

        @Test
        @DisplayName("excluir novamente um agricultor ja inativo continua retornando 204")
        void exclusaoRepetidaRetorna204() throws Exception {
            long id = cadastrarComSucesso(corpoAgricultor("Maria da Silva", "11122233396", "DAP-1")).get("id").asLong();

            excluirComSucesso(id);
            excluirComSucesso(id);

            assertThat(agricultorRepository.findById(id).orElseThrow().isAtivo()).isFalse();
            assertThat(agricultorRepository.count()).isEqualTo(1L);
        }

        @Test
        @DisplayName("exclusao de agricultor inexistente retorna 404")
        void exclusaoDeInexistenteRetorna404() throws Exception {
            excluir(999999).andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("exclusao preserva o registro e o CPF no banco")
        void exclusaoPreservaRegistroECpf() throws Exception {
            long id = cadastrarComSucesso(corpoAgricultor("Maria da Silva", "11122233396", "DAP-1")).get("id").asLong();

            excluirComSucesso(id);

            Agricultor persistido = agricultorRepository.findById(id).orElseThrow();
            assertThat(persistido.isAtivo()).isFalse();
            assertThat(persistido.getCpf()).isEqualTo("11122233396");
            assertThat(persistido.getNome()).isEqualTo("Maria da Silva");
            assertThat(agricultorRepository.count()).isEqualTo(1L);
        }

        @Test
        @DisplayName("exclusao preserva os vinculos com produtos e nao exclui os produtos")
        void exclusaoPreservaVinculosEProdutos() throws Exception {
            long id = cadastrarComSucesso(comProdutos(
                    corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira.getId())).get("id").asLong();

            excluirComSucesso(id);

            Agricultor persistido = agricultorRepository.buscarPorIdComProdutos(id).orElseThrow();
            assertThat(produtoIdsFromEntity(persistido)).containsExactly(macaxeira.getId());
            assertThat(produtoRepository.findById(macaxeira.getId())).isPresent();
            assertThat(produtoRepository.findById(macaxeira.getId()).orElseThrow().isAtivo()).isTrue();
        }

        @Test
        @DisplayName("exclusao preserva os recebimentos (entregas) relacionados")
        void exclusaoPreservaEntregasRelacionadas() throws Exception {
            long id = cadastrarComSucesso(corpoAgricultor("Maria da Silva", "11122233396", "DAP-1")).get("id").asLong();
            Agricultor agricultor = agricultorRepository.findById(id).orElseThrow();
            EntregaAgricultor entrega = entregaAgricultorRepository.save(EntregaAgricultor.builder()
                    .agricultor(agricultor)
                    .dataEntrega(LocalDate.of(2026, 1, 15))
                    .build());

            excluirComSucesso(id);

            assertThat(entregaAgricultorRepository.findById(entrega.getId())).isPresent();
            assertThat(entregaAgricultorRepository.findById(entrega.getId()).orElseThrow()
                    .getAgricultor().getId()).isEqualTo(id);
        }
    }

    @Nested
    @DisplayName("Produtos vinculados ao agricultor")
    class ProdutosVinculados {

        @Test
        @DisplayName("cadastro com produto ativo cria o vinculo")
        void cadastroComProdutoAtivoCriaVinculo() throws Exception {
            JsonNode criado = cadastrarComSucesso(comProdutos(
                    corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira.getId()));

            assertThat(produtoIds(criado)).containsExactly(macaxeira.getId());
        }

        @Test
        @DisplayName("cadastro com varios produtos ativos cria todos os vinculos")
        void cadastroComVariosProdutosAtivosCriaVinculos() throws Exception {
            JsonNode criado = cadastrarComSucesso(comProdutos(
                    corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"),
                    macaxeira.getId(), banana.getId()));

            assertThat(produtoIds(criado)).containsExactlyInAnyOrder(macaxeira.getId(), banana.getId());
        }

        @Test
        @DisplayName("cadastro sem produtos aceita a colecao vazia")
        void cadastroSemProdutosAceitaColecaoVazia() throws Exception {
            Map<String, Object> corpo = corpoAgricultor("Maria da Silva", "11122233396", "DAP-1");
            corpo.put("produtosFornecidos", new ArrayList<>());

            JsonNode criado = cadastrarComSucesso(corpo);

            assertThat(criado.get("produtosFornecidos")).isEmpty();
        }

        @Test
        @DisplayName("cadastro com colecao nula aceita e cria sem vinculos")
        void cadastroComColecaoNulaAceita() throws Exception {
            Map<String, Object> corpo = corpoAgricultor("Maria da Silva", "11122233396", "DAP-1");
            corpo.put("produtosFornecidos", null);

            JsonNode criado = cadastrarComSucesso(corpo);

            assertThat(criado.get("produtosFornecidos")).isEmpty();
        }

        @Test
        @DisplayName("cadastro com produto inexistente retorna 404")
        void cadastroComProdutoInexistenteRetorna404() throws Exception {
            mockMvc.perform(post(URL).header("Authorization", bearer(funcionario))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(comProdutos(corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"), 999999L))))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.mensagem").value("Produto nao encontrado: 999999"));
            assertThat(agricultorRepository.count()).isZero();
        }

        @Test
        @DisplayName("cadastro com produto inativo retorna 400")
        void cadastroComProdutoInativoRetorna400() throws Exception {
            desativarProduto(banana.getId());

            mockMvc.perform(post(URL).header("Authorization", bearer(funcionario))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(comProdutos(corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"), banana.getId()))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.mensagem", Matchers.containsString("Produto inativo nao pode ser associado")));
            assertThat(agricultorRepository.count()).isZero();
        }

        @Test
        @DisplayName("cadastro com referencia de produto sem id retorna 400")
        void cadastroComReferenciaSemIdRetorna400() throws Exception {
            Map<String, Object> corpo = corpoAgricultor("Maria da Silva", "11122233396", "DAP-1");
            corpo.put("produtosFornecidos", List.of(Map.of("nome", "Produto Fantasma")));

            mockMvc.perform(post(URL).header("Authorization", bearer(funcionario))
                            .contentType(MediaType.APPLICATION_JSON).content(json(corpo)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Referencia de produto sem id"));
            assertThat(agricultorRepository.count()).isZero();
        }

        @Test
        @DisplayName("cadastro com referencia nula na colecao retorna 400")
        void cadastroComReferenciaNulaRetorna400() throws Exception {
            List<Object> produtos = new ArrayList<>();
            produtos.add(null);
            Map<String, Object> corpo = corpoAgricultor("Maria da Silva", "11122233396", "DAP-1");
            corpo.put("produtosFornecidos", produtos);

            mockMvc.perform(post(URL).header("Authorization", bearer(funcionario))
                            .contentType(MediaType.APPLICATION_JSON).content(json(corpo)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Referencia de produto nao pode ser nula"));
            assertThat(agricultorRepository.count()).isZero();
        }

        @Test
        @DisplayName("desativar o produto nao remove o vinculo ja existente")
        void produtoDesativadoMantemVinculo() throws Exception {
            long id = cadastrarComSucesso(comProdutos(
                    corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira.getId())).get("id").asLong();

            desativarProduto(macaxeira.getId());

            JsonNode agricultor = getJson(URL + "/" + id);
            assertThat(produtoIds(agricultor)).containsExactly(macaxeira.getId());
            assertThat(agricultor.get("produtosFornecidos").get(0).get("ativo").asBoolean()).isFalse();
        }

        @Test
        @DisplayName("edicao mantendo vinculo com produto inativo e aceita")
        void edicaoMantendoVinculoComProdutoInativo() throws Exception {
            long id = cadastrarComSucesso(comProdutos(
                    corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira.getId())).get("id").asLong();
            desativarProduto(macaxeira.getId());

            JsonNode atualizado = editarComSucesso(id, comProdutos(
                    corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira.getId()));

            assertThat(produtoIds(atualizado)).containsExactly(macaxeira.getId());
        }

        @Test
        @DisplayName("edicao preserva vinculo inativo omitido da colecao")
        void edicaoPreservaVinculoInativoOmitido() throws Exception {
            long id = cadastrarComSucesso(comProdutos(
                    corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira.getId())).get("id").asLong();
            desativarProduto(macaxeira.getId());

            JsonNode atualizado = editarComSucesso(id,
                    comProdutos(corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"), banana.getId()));

            assertThat(produtoIds(atualizado)).containsExactlyInAnyOrder(macaxeira.getId(), banana.getId());
        }

        @Test
        @DisplayName("edicao com colecao vazia nao apaga vinculos inativos preservados")
        void edicaoComColecaoVaziaPreservaInativo() throws Exception {
            long id = cadastrarComSucesso(comProdutos(
                    corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira.getId())).get("id").asLong();
            desativarProduto(macaxeira.getId());
            Map<String, Object> corpo = corpoAgricultor("Maria da Silva", "11122233396", "DAP-1");
            corpo.put("produtosFornecidos", new ArrayList<>());

            JsonNode atualizado = editarComSucesso(id, corpo);

            assertThat(produtoIds(atualizado)).containsExactly(macaxeira.getId());
        }

        @Test
        @DisplayName("edicao rejeita produto inativo que nao estava vinculado")
        void edicaoRejeitaProdutoInativoNaoVinculado() throws Exception {
            long id = cadastrarComSucesso(comProdutos(
                    corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira.getId())).get("id").asLong();
            desativarProduto(banana.getId());

            mockMvc.perform(put(URL + "/" + id).header("Authorization", bearer(funcionario))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(comProdutos(corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"),
                                    macaxeira.getId(), banana.getId()))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem", Matchers.containsString("Produto inativo nao pode ser associado")));
            assertThat(produtoIds(getJson(URL + "/" + id))).containsExactly(macaxeira.getId());
        }

        @Test
        @DisplayName("edicao rejeita produto inexistente e nao altera os dados")
        void edicaoRejeitaProdutoInexistente() throws Exception {
            long id = cadastrarComSucesso(comProdutos(
                    corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira.getId())).get("id").asLong();

            mockMvc.perform(put(URL + "/" + id).header("Authorization", bearer(funcionario))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(comProdutos(corpoAgricultor("Nome Alterado", "11122233396", "DAP-9"),
                                    banana.getId(), 999999L))))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.mensagem").value("Produto nao encontrado: 999999"));

            JsonNode preservado = getJson(URL + "/" + id);
            assertThat(preservado.get("nome").asText()).isEqualTo("Maria da Silva");
            assertThat(preservado.get("numeroDap").asText()).isEqualTo("DAP-1");
            assertThat(produtoIds(preservado)).containsExactly(macaxeira.getId());
        }

        @Test
        @DisplayName("edicao rejeita referencia de produto sem id")
        void edicaoRejeitaReferenciaSemId() throws Exception {
            long id = cadastrarComSucesso(comProdutos(
                    corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira.getId())).get("id").asLong();
            Map<String, Object> corpo = corpoAgricultor("Maria da Silva", "11122233396", "DAP-1");
            corpo.put("produtosFornecidos", List.of(Map.of("nome", "Produto Fantasma")));

            mockMvc.perform(put(URL + "/" + id).header("Authorization", bearer(funcionario))
                            .contentType(MediaType.APPLICATION_JSON).content(json(corpo)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Referencia de produto sem id"));
        }

        @Test
        @DisplayName("edicao rejeita referencia nula dentro da colecao")
        void edicaoRejeitaReferenciaNula() throws Exception {
            long id = cadastrarComSucesso(comProdutos(
                    corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira.getId())).get("id").asLong();
            List<Object> produtos = new ArrayList<>();
            produtos.add(null);
            Map<String, Object> corpo = corpoAgricultor("Maria da Silva", "11122233396", "DAP-1");
            corpo.put("produtosFornecidos", produtos);

            mockMvc.perform(put(URL + "/" + id).header("Authorization", bearer(funcionario))
                            .contentType(MediaType.APPLICATION_JSON).content(json(corpo)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Referencia de produto nao pode ser nula"));
        }

        @Test
        @DisplayName("remocao explicita de vinculo inativo por produtosRemovidos e permitida")
        void remocaoExplicitaDeVinculoInativoEhPermitida() throws Exception {
            long id = cadastrarComSucesso(comProdutos(
                    corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira.getId())).get("id").asLong();
            desativarProduto(macaxeira.getId());

            JsonNode atualizado = editarComSucesso(id, comProdutosRemovidos(
                    corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira.getId()));

            assertThat(atualizado.get("produtosFornecidos")).isEmpty();
            assertThat(produtoIds(getJson(URL + "/" + id))).isEmpty();
        }

        @Test
        @DisplayName("remocao explicita preserva os demais vinculos inativos nao informados")
        void remocaoExplicitaPreservaDemaisInativos() throws Exception {
            long id = cadastrarComSucesso(comProdutos(
                    corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"),
                    macaxeira.getId(), banana.getId())).get("id").asLong();
            desativarProduto(macaxeira.getId());
            desativarProduto(banana.getId());

            JsonNode atualizado = editarComSucesso(id, comProdutosRemovidos(
                    corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira.getId()));

            assertThat(produtoIds(atualizado)).containsExactly(banana.getId());
        }

        @Test
        @DisplayName("remocao explicita de vinculo inexistente retorna 400")
        void remocaoExplicitaDeVinculoInexistenteRetorna400() throws Exception {
            long id = cadastrarComSucesso(comProdutos(
                    corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira.getId())).get("id").asLong();
            desativarProduto(banana.getId());

            mockMvc.perform(put(URL + "/" + id).header("Authorization", bearer(funcionario))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(comProdutosRemovidos(
                                    corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"), banana.getId()))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Vinculo nao encontrado para o produto: " + banana.getId()));
        }

        @Test
        @DisplayName("remocao explicita de vinculo de outro agricultor retorna 400")
        void remocaoExplicitaDeVinculoDeOutroAgricultorRetorna400() throws Exception {
            cadastrarComSucesso(comProdutos(
                    corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira.getId()));
            long outroId = cadastrarComSucesso(
                    corpoAgricultor("Jose Souza", "99988877766", "DAP-2")).get("id").asLong();
            desativarProduto(macaxeira.getId());

            mockMvc.perform(put(URL + "/" + outroId).header("Authorization", bearer(funcionario))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(comProdutosRemovidos(
                                    corpoAgricultor("Jose Souza", "99988877766", "DAP-2"), macaxeira.getId()))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Vinculo nao encontrado para o produto: " + macaxeira.getId()));
        }

        @Test
        @DisplayName("remocao explicita de produto ativo retorna 400")
        void remocaoExplicitaDeProdutoAtivoRetorna400() throws Exception {
            long id = cadastrarComSucesso(comProdutos(
                    corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira.getId())).get("id").asLong();

            mockMvc.perform(put(URL + "/" + id).header("Authorization", bearer(funcionario))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(comProdutosRemovidos(
                                    corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira.getId()))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem", Matchers.containsString("Produto ativo nao pode ser removido")));
            assertThat(produtoIds(getJson(URL + "/" + id))).containsExactly(macaxeira.getId());
        }

        @Test
        @DisplayName("remover e manter o mesmo produto na mesma requisicao retorna 400")
        void remocaoEEnvioDoMesmoProdutoRetorna400() throws Exception {
            long id = cadastrarComSucesso(comProdutos(
                    corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira.getId())).get("id").asLong();
            desativarProduto(macaxeira.getId());
            Map<String, Object> corpo = comProdutos(
                    corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira.getId());
            comProdutosRemovidos(corpo, macaxeira.getId());

            mockMvc.perform(put(URL + "/" + id).header("Authorization", bearer(funcionario))
                            .contentType(MediaType.APPLICATION_JSON).content(json(corpo)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem",
                            Matchers.containsString("Produto nao pode ser removido e mantido na mesma requisicao")));
        }

        @Test
        @DisplayName("remocao explicita nao persiste parcialmente quando outro produto e invalido")
        void remocaoExplicitaNaoPersisteParcialmenteComProdutoInvalido() throws Exception {
            long id = cadastrarComSucesso(comProdutos(
                    corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira.getId())).get("id").asLong();
            desativarProduto(macaxeira.getId());
            Map<String, Object> corpo = comProdutos(
                    corpoAgricultor("Nome Alterado", "11122233396", "DAP-9"), banana.getId(), 999999L);
            comProdutosRemovidos(corpo, macaxeira.getId());

            mockMvc.perform(put(URL + "/" + id).header("Authorization", bearer(funcionario))
                            .contentType(MediaType.APPLICATION_JSON).content(json(corpo)))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.mensagem").value("Produto nao encontrado: 999999"));

            JsonNode preservado = getJson(URL + "/" + id);
            assertThat(preservado.get("nome").asText()).isEqualTo("Maria da Silva");
            assertThat(preservado.get("numeroDap").asText()).isEqualTo("DAP-1");
            assertThat(produtoIds(preservado)).containsExactly(macaxeira.getId());
        }

        @Test
        @DisplayName("produtosRemovidos e write-only e nao aparece nas respostas")
        void produtosRemovidosNaoApareceNasRespostas() throws Exception {
            long id = cadastrarComSucesso(comProdutos(
                    corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira.getId())).get("id").asLong();
            desativarProduto(macaxeira.getId());

            JsonNode atualizado = editarComSucesso(id, comProdutosRemovidos(
                    corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira.getId()));

            assertThat(atualizado.has("produtosRemovidos")).isFalse();
            assertThat(getJson(URL + "/" + id).has("produtosRemovidos")).isFalse();
        }

        @Test
        @DisplayName("vinculo removido nao pode ser recriado enquanto o produto estiver inativo")
        void vinculoRemovidoNaoPodeSerRecriadoEnquantoInativo() throws Exception {
            long id = cadastrarComSucesso(comProdutos(
                    corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira.getId())).get("id").asLong();
            desativarProduto(macaxeira.getId());
            // Simula um vinculo removido antes da desativacao do produto.
            Agricultor persistido = agricultorRepository.buscarPorIdComProdutos(id).orElseThrow();
            persistido.getProdutosFornecidos().clear();
            agricultorRepository.saveAndFlush(persistido);

            mockMvc.perform(put(URL + "/" + id).header("Authorization", bearer(funcionario))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(comProdutos(corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"),
                                    macaxeira.getId()))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem", Matchers.containsString("Produto inativo nao pode ser associado")));
        }
    }

    @Nested
    @DisplayName("Seguranca do modulo")
    class Seguranca {

        @Test
        @DisplayName("requisicao sem autenticacao retorna 401")
        void requisicaoSemAutenticacaoRetorna401() throws Exception {
            mockMvc.perform(get(URL)).andExpect(status().isUnauthorized());
            mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                            .content(json(corpoAgricultor("Maria", "11122233396", "DAP-1"))))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("requisicao com token valido de funcionario acessa o modulo")
        void funcionarioAutenticadoAcessaModulo() throws Exception {
            mockMvc.perform(get(URL).header("Authorization", bearer(funcionario)))
                    .andExpect(status().isOk());
            mockMvc.perform(post(URL).header("Authorization", bearer(funcionario))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(corpoAgricultor("Maria", "11122233396", "DAP-1"))))
                    .andExpect(status().isCreated());
        }

        @Test
        @DisplayName("requisicao com token valido de administrador acessa o modulo")
        void administradorAutenticadoAcessaModulo() throws Exception {
            mockMvc.perform(get(URL).header("Authorization", bearer(administrador)))
                    .andExpect(status().isOk());
            mockMvc.perform(post(URL).header("Authorization", bearer(administrador))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(corpoAgricultor("Jose", "11122233396", "DAP-1"))))
                    .andExpect(status().isCreated());
        }

        @Test
        @DisplayName("token de funcionario permanece valido apos novembro de 2025 no filtro JWT")
        void tokenValidoEhAceitoEmTodasAsOperacoesDoModulo() throws Exception {
            long id = cadastrarComSucesso(corpoAgricultor("Maria da Silva", "11122233396", "DAP-1")).get("id").asLong();
            mockMvc.perform(get(URL + "/" + id).header("Authorization", bearer(funcionario)))
                    .andExpect(status().isOk());
            mockMvc.perform(put(URL + "/" + id).header("Authorization", bearer(funcionario))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(corpoAgricultor("Maria Souza", "11122233396", "DAP-1"))))
                    .andExpect(status().isOk());
            mockMvc.perform(delete(URL + "/" + id).header("Authorization", bearer(funcionario)))
                    .andExpect(status().isNoContent());
        }
    }

    @Nested
    @DisplayName("Contrato de resposta dos DTOs")
    class ContratoResposta {

        @Test
        @DisplayName("listagem retorna objeto paginado com content, metadados e somente ativos")
        void listagemRetornaObjetoPaginado() throws Exception {
            cadastrarComSucesso(corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"));

            mockMvc.perform(get(URL).header("Authorization", bearer(funcionario)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content").isArray())
                    .andExpect(jsonPath("$.content[0].id").isNumber())
                    .andExpect(jsonPath("$.content[0].nome").value("Maria da Silva"))
                    .andExpect(jsonPath("$.page").value(0))
                    .andExpect(jsonPath("$.size").value(10))
                    .andExpect(jsonPath("$.totalElements").value(1))
                    .andExpect(jsonPath("$.totalPages").value(1))
                    .andExpect(jsonPath("$.first").value(true))
                    .andExpect(jsonPath("$.last").value(true));
        }

        @Test
        @DisplayName("resposta preserva endereco aninhado, produtos e campos consumidos")
        void respostaPreservaCamposConsumidosPeloFrontend() throws Exception {
            Map<String, Object> corpo = corpoAgricultor("Maria da Silva", "680.486.452-24", "DAP-1");
            corpo.put("endereco", Map.of(
                    "logradouro", "Rua A", "numero", "10", "complemento", "Casa 1",
                    "bairroComunidade", "Centro",
                    "cidade", "Barcarena", "uf", "PA", "cep", "68447000"));
            JsonNode criado = cadastrarComSucesso(comProdutos(corpo, macaxeira.getId()));

            assertThat(criado.get("id").asLong()).isPositive();
            assertThat(criado.get("cpf").asText()).isEqualTo("68048645224");
            assertThat(criado.get("email").asText()).isEqualTo("agricultor@exemplo.com");
            assertThat(criado.get("telefone").asText()).isEqualTo("91999990000");
            assertThat(criado.get("validadeDap").asText()).isEqualTo("2030-12-31");
            assertThat(criado.get("dapVencida").asBoolean()).isFalse();
            assertThat(criado.get("ativo").asBoolean()).isTrue();
            assertThat(criado.get("endereco").get("bairroComunidade").asText()).isEqualTo("Centro");
            assertThat(criado.get("endereco").has("localidadeRegiao")).isFalse();
            assertThat(criado.get("endereco").get("cidade").asText()).isEqualTo("Barcarena");
            assertThat(criado.get("endereco").get("uf").asText()).isEqualTo("PA");
            assertThat(criado.get("produtosFornecidos").get(0).get("id").asLong()).isEqualTo(macaxeira.getId());
            assertThat(criado.get("produtosFornecidos").get(0).get("nome").asText()).isEqualTo("Macaxeira");
        }

        @Test
        @DisplayName("resposta nao expoe propriedades internas nem produtosRemovidos")
        void respostaNaoExpoePropriedadesInternas() throws Exception {
            JsonNode criado = cadastrarComSucesso(corpoAgricultor("Maria da Silva", "11122233396", "DAP-1"));

            assertThat(criado.has("produtosRemovidos")).isFalse();
            assertThat(criado.has("handler")).isFalse();
            assertThat(criado.has("hibernateLazyInitializer")).isFalse();
        }
    }

    @Nested
    @DisplayName("Protecao de entrada contra mass assignment")
    class ProtecaoEntrada {

        @Test
        @DisplayName("id enviado no POST e ignorado e o banco gera o identificador")
        void idEnviadoNoPostEhIgnorado() throws Exception {
            Map<String, Object> corpo = corpoAgricultor("Maria da Silva", "11122233396", "DAP-1");
            corpo.put("id", 999999L);

            JsonNode criado = cadastrarComSucesso(corpo);

            assertThat(criado.get("id").asLong()).isPositive().isNotEqualTo(999999L);
            assertThat(agricultorRepository.count()).isEqualTo(1L);
            assertThat(agricultorRepository.existsById(999999L)).isFalse();
        }

        @Test
        @DisplayName("ativo=false enviado no POST nao impede o cadastro como ativo")
        void ativoEnviadoNoPostEhIgnorado() throws Exception {
            Map<String, Object> corpo = corpoAgricultor("Maria da Silva", "11122233396", "DAP-1");
            corpo.put("ativo", false);

            JsonNode criado = cadastrarComSucesso(corpo);

            assertThat(criado.get("ativo").asBoolean()).isTrue();
        }

        @Test
        @DisplayName("ativo=true enviado no PUT nao reativa um agricultor excluido")
        void ativoEnviadoNoPutNaoReativa() throws Exception {
            long id = cadastrarComSucesso(corpoAgricultor("Maria da Silva", "11122233396", "DAP-1")).get("id").asLong();
            excluirComSucesso(id);

            Map<String, Object> corpo = corpoAgricultor("Maria da Silva", "11122233396", "DAP-1");
            corpo.put("ativo", true);

            JsonNode atualizado = editarComSucesso(id, corpo);

            assertThat(atualizado.get("ativo").asBoolean()).isFalse();
            assertThat(getJson(URL + "/" + id).get("ativo").asBoolean()).isFalse();
            assertThat(nomesDaPagina(getJson(URL))).doesNotContain("Maria da Silva");
        }

        @Test
        @DisplayName("atributos extras de produto sao ignorados e o produto e carregado do banco")
        void atributosDeProdutoSaoIgnorados() throws Exception {
            Map<String, Object> corpo = corpoAgricultor("Maria da Silva", "11122233396", "DAP-1");
            List<Map<String, Object>> produtos = new ArrayList<>();
            produtos.add(Map.of("id", macaxeira.getId(), "nome", "Produto Falso",
                    "precoKg", 999.0, "ativo", false));
            corpo.put("produtosFornecidos", produtos);

            JsonNode criado = cadastrarComSucesso(corpo);

            JsonNode produto = criado.get("produtosFornecidos").get(0);
            assertThat(produto.get("id").asLong()).isEqualTo(macaxeira.getId());
            assertThat(produto.get("nome").asText()).isEqualTo("Macaxeira");
            assertThat(produto.get("precoKg").asDouble()).isEqualTo(4.5);
            assertThat(produto.get("ativo").asBoolean()).isTrue();
            assertThat(produtoRepository.count()).isEqualTo(2L);
        }

        @Test
        @DisplayName("cpf enviado no PUT nao altera o CPF persistido e nao duplica")
        void cpfEnviadoNoPutNaoAlteraCpf() throws Exception {
            long id = cadastrarComSucesso(corpoAgricultor("Maria da Silva", "11122233396", "DAP-1")).get("id").asLong();

            JsonNode atualizado = editarComSucesso(id, corpoAgricultor("Maria da Silva", "99999999999", "DAP-1"));

            assertThat(atualizado.get("cpf").asText()).isEqualTo("11122233396");
            assertThat(agricultorRepository.findByCpf("11122233396")).isPresent();
            assertThat(agricultorRepository.findByCpf("99999999999")).isEmpty();
        }
    }
}
