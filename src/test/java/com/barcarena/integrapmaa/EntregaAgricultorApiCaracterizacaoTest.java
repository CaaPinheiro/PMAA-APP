package com.barcarena.integrapmaa;

import com.barcarena.integrapmaa.model.Agricultor;
import com.barcarena.integrapmaa.model.EntregaAgricultor;
import com.barcarena.integrapmaa.model.Funcionario;
import com.barcarena.integrapmaa.model.ItemEntregaAgricultor;
import com.barcarena.integrapmaa.model.Pagamento;
import com.barcarena.integrapmaa.model.Produto;
import com.barcarena.integrapmaa.model.enums.Papel;
import com.barcarena.integrapmaa.repository.AgricultorRepository;
import com.barcarena.integrapmaa.repository.EntregaAgricultorRepository;
import com.barcarena.integrapmaa.repository.FuncionarioRepository;
import com.barcarena.integrapmaa.repository.PagamentoRepository;
import com.barcarena.integrapmaa.repository.ProdutoRepository;
import com.barcarena.integrapmaa.security.JwtService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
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
import java.util.Arrays;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Caracteriza o contrato HTTP atual de /api/entregas-agricultor (RF06).
 *
 * Nao testa funcionalidades ainda inexistentes (periodo, busca, ordenacao ou
 * paginacao). O objetivo e congelar o comportamento observado antes de
 * qualquer evolucao do backend.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:entrega-agricultor-api-caracterizacao;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.abrir-navegador=false",
        "spring.main.headless=true"
})
@AutoConfigureMockMvc
class EntregaAgricultorApiCaracterizacaoTest {

    private static final String URL = "/api/entregas-agricultor";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AgricultorRepository agricultorRepository;

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private FuncionarioRepository funcionarioRepository;

    @Autowired
    private EntregaAgricultorRepository entregaAgricultorRepository;

    @Autowired
    private PagamentoRepository pagamentoRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @PersistenceContext
    private EntityManager entityManager;

    private Funcionario atendente;
    private Funcionario administrador;
    private Funcionario recebedor;
    private Funcionario recebedorInativo;
    private Agricultor maria;
    private Agricultor joao;
    private Produto macaxeira;
    private Produto banana;

    @BeforeEach
    void prepararCenario() {
        pagamentoRepository.deleteAll();
        entregaAgricultorRepository.deleteAll();
        agricultorRepository.deleteAll();
        produtoRepository.deleteAll();
        funcionarioRepository.deleteAll();

        administrador = funcionarioRepository.save(Funcionario.builder()
                .nome("Administrador Entregas").cargo("Administrador").login("admin.entregas")
                .senha(passwordEncoder.encode("senha123")).papel(Papel.ADMINISTRADOR).ativo(true).build());
        atendente = funcionarioRepository.save(Funcionario.builder()
                .nome("Atendente Entregas").cargo("Atendente").login("atendente.entregas")
                .senha(passwordEncoder.encode("senha123")).papel(Papel.FUNCIONARIO).ativo(true).build());
        recebedor = funcionarioRepository.save(Funcionario.builder()
                .nome("Recebedor Entregas").cargo("Recebedor").login("recebedor.entregas")
                .senha(passwordEncoder.encode("senha123")).papel(Papel.FUNCIONARIO).ativo(true).build());
        recebedorInativo = funcionarioRepository.save(Funcionario.builder()
                .nome("Recebedor Inativo").cargo("Recebedor").login("recebedor.inativo")
                .senha(passwordEncoder.encode("senha123")).papel(Papel.FUNCIONARIO).ativo(false).build());

        maria = agricultorRepository.save(Agricultor.builder()
                .nome("Maria da Silva").cpf("11122233396").numeroDap("DAP-MARIA")
                .validadeDap(LocalDate.of(2030, 12, 31)).ativo(true).build());
        joao = agricultorRepository.save(Agricultor.builder()
                .nome("Joao Souza").cpf("99988877766").numeroDap("DAP-JOAO")
                .validadeDap(LocalDate.of(2030, 12, 31)).ativo(true).build());

        macaxeira = produtoRepository.save(Produto.builder()
                .nome("Macaxeira").precoKg(BigDecimal.valueOf(4.5)).ativo(true).build());
        banana = produtoRepository.save(Produto.builder()
                .nome("Banana").precoKg(BigDecimal.valueOf(3.2)).ativo(true).build());
    }

    // ------------------------------------------------------------- helpers

    private String bearer(Funcionario dono) {
        return "Bearer " + jwtService.gerarToken(
                dono.getLogin(), dono.getPapel().name(), dono.getId(), dono.getVersaoSessao());
    }

    private String json(Object corpo) throws Exception {
        return objectMapper.writeValueAsString(corpo);
    }

    private Map<String, Object> item(Long produtoId, double quantidadeKg) {
        Map<String, Object> item = new LinkedHashMap<>();
        if (produtoId != null) {
            item.put("produto", Map.of("id", produtoId));
        }
        item.put("quantidadeKg", quantidadeKg);
        return item;
    }

    private Map<String, Object> corpo(Long agricultorId, String dataEntrega,
                                      List<Map<String, Object>> itens) {
        Map<String, Object> corpo = new LinkedHashMap<>();
        if (agricultorId != null) {
            corpo.put("agricultor", Map.of("id", agricultorId));
        }
        if (dataEntrega != null) {
            corpo.put("dataEntrega", dataEntrega);
        }
        if (itens != null) {
            corpo.put("itens", itens);
        }
        return corpo;
    }

    private Map<String, Object> corpoComResponsavel(Long agricultorId, String dataEntrega,
                                                    Long responsavelId,
                                                    List<Map<String, Object>> itens) {
        Map<String, Object> corpo = new LinkedHashMap<>();
        if (agricultorId != null) {
            corpo.put("agricultor", Map.of("id", agricultorId));
        }
        if (dataEntrega != null) {
            corpo.put("dataEntrega", dataEntrega);
        }
        if (itens != null) {
            corpo.put("itens", itens);
        }
        if (responsavelId != null) {
            corpo.put("registradoPor", Map.of("id", responsavelId));
        }
        return corpo;
    }

    private ResultActions postar(Map<String, Object> corpo, Funcionario quem) throws Exception {
        return mockMvc.perform(post(URL)
                .header("Authorization", bearer(quem))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(corpo)));
    }

    private JsonNode cadastrar(Map<String, Object> corpo, Funcionario quem) throws Exception {
        String resposta = postar(corpo, quem)
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return objectMapper.readTree(resposta);
    }

    @SafeVarargs
    private final JsonNode cadastrarRecebimento(Long agricultorId, String dataEntrega,
                                                Map<String, Object>... itens) throws Exception {
        return cadastrar(corpo(agricultorId, dataEntrega, Arrays.asList(itens)), atendente);
    }

    @SafeVarargs
    private final JsonNode cadastrarComo(Funcionario autenticado, Long agricultorId, String dataEntrega,
                                         Map<String, Object>... itens) throws Exception {
        return cadastrar(corpo(agricultorId, dataEntrega, Arrays.asList(itens)), autenticado);
    }

    private JsonNode getJson(String url) throws Exception {
        return getJson(url, atendente);
    }

    private JsonNode getJson(String url, Funcionario usuario) throws Exception {
        String resposta = mockMvc.perform(get(url).header("Authorization", bearer(usuario)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return objectMapper.readTree(resposta);
    }

    private EntregaAgricultor buscarEntrega(long id) {
        return entregaAgricultorRepository.findById(id).orElseThrow();
    }

    private Pagamento registrarPagamento(Agricultor agricultor, int mes, int ano) {
        return pagamentoRepository.save(Pagamento.builder()
                .agricultor(agricultor)
                .autorizadoPor(administrador)
                .mesReferencia(mes)
                .anoReferencia(ano)
                .valorTotal(new BigDecimal("100.00"))
                .quantidadeTotalKg(new BigDecimal("10.000"))
                .totalEntregas(1)
                .dataPagamento(LocalDate.now())
                .build());
    }

    private List<String> campos(JsonNode node) {
        List<String> nomes = new ArrayList<>();
        Iterator<String> iterator = node.fieldNames();
        iterator.forEachRemaining(nomes::add);
        return nomes;
    }

    private JsonNode conteudo(JsonNode pagina) {
        return pagina.get("content");
    }

    @Nested
    class SaldoEAutorizacao {

        @Test
        @DisplayName("saldo e autorizacao preservam JSON numerico com valores BigDecimal")
        void contratoJsonDeSaldoEPagamentoMantemPrecisao() throws Exception {
            macaxeira.setPrecoKg(new BigDecimal("1.01"));
            produtoRepository.save(macaxeira);
            JsonNode entrega = cadastrarRecebimento(maria.getId(), "2026-05-10",
                    item(macaxeira.getId(), 1.005));

            String urlSaldo = "/api/saldos/agricultor/" + maria.getId() + "?mes=5&ano=2026";
            JsonNode saldo = getJson(urlSaldo, administrador);
            assertThat(saldo.get("quantidadeTotalKg").isNumber()).isTrue();
            assertThat(saldo.get("quantidadeTotalKg").decimalValue())
                    .isEqualByComparingTo("1.005");
            assertThat(saldo.get("valorTotal").decimalValue()).isEqualByComparingTo("1.02");
            assertThat(saldo.get("itens").get(0).get("precoUnitario").decimalValue())
                    .isEqualByComparingTo("1.01");
            assertThat(entrega.get("itens").get(0).get("quantidadeKg").isNumber()).isTrue();

            String corpoAutorizacao = json(Map.of(
                    "agricultorId", maria.getId(),
                    "mes", 5,
                    "ano", 2026));
            String respostaPagamento = mockMvc.perform(post("/api/pagamentos/autorizar")
                            .header("Authorization", bearer(administrador))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(corpoAutorizacao))
                    .andExpect(status().isCreated())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                    .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
            JsonNode pagamento = objectMapper.readTree(respostaPagamento);
            assertThat(pagamento.get("valorTotal").isNumber()).isTrue();
            assertThat(pagamento.get("valorTotal").decimalValue()).isEqualByComparingTo("1.02");
            assertThat(pagamento.get("quantidadeTotalKg").decimalValue())
                    .isEqualByComparingTo("1.005");
            assertThat(getJson(urlSaldo, administrador).get("pago").asBoolean()).isTrue();

            mockMvc.perform(delete("/api/pagamentos/" + pagamento.get("id").asLong())
                            .header("Authorization", bearer(administrador)))
                    .andExpect(status().isNoContent());
            assertThat(getJson(urlSaldo, administrador).get("pago").asBoolean()).isFalse();
        }
    }

    // ----------------------------------------------------------- A. consulta

    @Nested
    @DisplayName("Consulta de recebimentos")
    class Consulta {

        @Test
        @DisplayName("GET retorna o envelope paginado com content")
        void listagemRetornaEnvelopePaginado() throws Exception {
            cadastrarRecebimento(maria.getId(), "2026-05-10", item(macaxeira.getId(), 10.0));

            mockMvc.perform(get(URL).header("Authorization", bearer(atendente)))
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.content").isArray())
                    .andExpect(jsonPath("$.content", hasSize(1)))
                    .andExpect(jsonPath("$.page").value(0))
                    .andExpect(jsonPath("$.size").value(10))
                    .andExpect(jsonPath("$.totalElements").value(1))
                    .andExpect(jsonPath("$.totalPages").value(1))
                    .andExpect(jsonPath("$.first").value(true))
                    .andExpect(jsonPath("$.last").value(true));
        }

        @Test
        @DisplayName("listagem ordena por data de entrega decrescente")
        void listagemOrdenaPorDataDecrescente() throws Exception {
            JsonNode antiga = cadastrarRecebimento(maria.getId(), "2026-01-10", item(macaxeira.getId(), 1.0));
            JsonNode recente = cadastrarRecebimento(maria.getId(), "2026-03-05", item(macaxeira.getId(), 2.0));

            JsonNode lista = conteudo(getJson(URL));

            assertThat(lista).hasSize(2);
            assertThat(lista.get(0).get("id").asLong()).isEqualTo(recente.get("id").asLong());
            assertThat(lista.get(1).get("id").asLong()).isEqualTo(antiga.get("id").asLong());
        }

        @Test
        @DisplayName("listagem desempata a mesma data pelo id decrescente")
        void listagemDesempataPorIdDecrescente() throws Exception {
            JsonNode primeira = cadastrarRecebimento(maria.getId(), "2026-03-05", item(macaxeira.getId(), 1.0));
            JsonNode segunda = cadastrarRecebimento(maria.getId(), "2026-03-05", item(banana.getId(), 1.0));

            JsonNode lista = conteudo(getJson(URL));

            assertThat(lista).hasSize(2);
            assertThat(lista.get(0).get("id").asLong()).isEqualTo(segunda.get("id").asLong());
            assertThat(lista.get(1).get("id").asLong()).isEqualTo(primeira.get("id").asLong());
        }

        @Test
        @DisplayName("GET com agricultorId filtra pelo agricultor informado")
        void listagemFiltraPorAgricultor() throws Exception {
            cadastrarRecebimento(maria.getId(), "2026-05-10", item(macaxeira.getId(), 1.0));
            cadastrarRecebimento(maria.getId(), "2026-05-11", item(macaxeira.getId(), 2.0));
            cadastrarRecebimento(joao.getId(), "2026-05-12", item(banana.getId(), 3.0));

            JsonNode lista = conteudo(getJson(URL + "?agricultorId=" + maria.getId()));

            assertThat(lista).hasSize(2);
            for (JsonNode entrega : lista) {
                assertThat(entrega.get("agricultor").get("id").asLong()).isEqualTo(maria.getId());
            }
        }

        @Test
        @DisplayName("agricultor sem recebimentos retorna lista vazia")
        void agricultorSemRecebimentosRetornaVazio() throws Exception {
            cadastrarRecebimento(maria.getId(), "2026-05-10", item(macaxeira.getId(), 1.0));

            JsonNode lista = conteudo(getJson(URL + "?agricultorId=" + joao.getId()));

            assertThat(lista).isEmpty();
        }

        @Test
        @DisplayName("filtro por agricultor inexistente retorna lista vazia")
        void agricultorInexistenteRetornaVazio() throws Exception {
            cadastrarRecebimento(maria.getId(), "2026-05-10", item(macaxeira.getId(), 1.0));

            JsonNode lista = conteudo(getJson(URL + "?agricultorId=999999"));

            assertThat(lista).isEmpty();
        }

        @Test
        @DisplayName("recebimento legado sem responsavel continua listado e filtravel")
        void recebimentoLegadoSemResponsavelContinuaListado() throws Exception {
            entregaAgricultorRepository.save(EntregaAgricultor.builder()
                    .agricultor(maria)
                    .dataEntrega(LocalDate.of(2025, 1, 1))
                    .registradoPor(null)
                    .build());

            JsonNode lista = conteudo(getJson(URL));
            assertThat(lista).hasSize(1);
            assertThat(lista.get(0).get("registradoPor").isNull()).isTrue();

            // O left join da pesquisa nao pode descartar registros sem responsavel.
            assertThat(conteudo(getJson(URL + "?q=Maria"))).hasSize(1);
        }

        @Test
        @DisplayName("recebimento historico com funcionario depois inativado continua acessivel")
        void recebimentoHistoricoComFuncionarioInativoContinuaAcessivel() throws Exception {
            JsonNode criado = cadastrarComo(recebedor, maria.getId(), "2026-05-10",
                    item(macaxeira.getId(), 1.0));

            recebedor.setAtivo(false);
            funcionarioRepository.save(recebedor);

            JsonNode entrega = getJson(URL + "/" + criado.get("id").asLong());

            assertThat(entrega.get("registradoPor").get("id").asLong()).isEqualTo(recebedor.getId());
            assertThat(entrega.get("registradoPor").get("nome").asText()).isEqualTo("Recebedor Entregas");
            assertThat(conteudo(getJson(URL))).hasSize(1);
        }

        @Test
        @DisplayName("consulta individual retorna o recebimento correto")
        void consultaIndividualRetornaRecebimentoCorreto() throws Exception {
            JsonNode criado = cadastrarRecebimento(maria.getId(), "2026-05-10", item(macaxeira.getId(), 12.5));

            JsonNode buscado = getJson(URL + "/" + criado.get("id").asLong());

            assertThat(buscado.get("id").asLong()).isEqualTo(criado.get("id").asLong());
            assertThat(buscado.get("dataEntrega").asText()).isEqualTo("2026-05-10");
            assertThat(buscado.get("agricultor").get("id").asLong()).isEqualTo(maria.getId());
            assertThat(buscado.get("itens")).hasSize(1);
            assertThat(buscado.get("itens").get(0).get("quantidadeKg").asDouble()).isEqualTo(12.5);
        }

        @Test
        @DisplayName("consulta individual de id inexistente retorna 404")
        void consultaIndividualDeIdInexistenteRetorna404() throws Exception {
            mockMvc.perform(get(URL + "/999999").header("Authorization", bearer(atendente)))
                    .andExpect(status().isNotFound())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.status").value(404))
                    .andExpect(jsonPath("$.mensagem", containsString("Entrega nao encontrada")));
        }

        @Test
        @DisplayName("itens seguem o contrato atual e nao expoem subtotal nem a referencia ao pai")
        void itensSeguemContratoAtual() throws Exception {
            JsonNode criado = cadastrarRecebimento(maria.getId(), "2026-05-10", item(macaxeira.getId(), 2.0));

            JsonNode item = getJson(URL + "/" + criado.get("id").asLong()).get("itens").get(0);

            assertThat(campos(item))
                    .containsExactlyInAnyOrder("id", "produto", "quantidadeKg", "precoPraticado");
            assertThat(item.get("produto").get("id").asLong()).isEqualTo(macaxeira.getId());
            assertThat(item.get("produto").get("nome").asText()).isEqualTo("Macaxeira");
            assertThat(item.get("produto").get("precoKg").asDouble()).isEqualTo(4.5);
            assertThat(item.get("produto").get("ativo").asBoolean()).isTrue();
            assertThat(item.get("precoPraticado").asDouble()).isEqualTo(4.5);
            assertThat(item.has("entregaAgricultor")).isFalse();
            assertThat(item.has("subtotal")).isFalse();
        }

        @Test
        @DisplayName("agricultor e registradoPor seguem o contrato atual e nao expoem senha")
        void agricultorERegistradoPorSeguemContratoAtual() throws Exception {
            JsonNode criado = cadastrarRecebimento(maria.getId(), "2026-05-10", item(macaxeira.getId(), 2.0));

            JsonNode entrega = getJson(URL + "/" + criado.get("id").asLong());
            JsonNode agricultor = entrega.get("agricultor");
            JsonNode registradoPor = entrega.get("registradoPor");

            assertThat(campos(agricultor)).contains(
                    "id", "nome", "cpf", "numeroDap", "validadeDap", "dapVencida",
                    "endereco", "produtosFornecidos", "ativo");
            assertThat(agricultor.get("nome").asText()).isEqualTo("Maria da Silva");
            assertThat(agricultor.get("cpf").asText()).isEqualTo("11122233396");

            assertThat(campos(registradoPor)).containsExactlyInAnyOrder("id", "nome", "cargo");
            assertThat(registradoPor.get("id").asLong()).isEqualTo(atendente.getId());
            assertThat(registradoPor.get("nome").asText()).isEqualTo("Atendente Entregas");
            assertThat(registradoPor.get("cargo").asText()).isEqualTo("Atendente");
            assertThat(registradoPor.has("login")).isFalse();
            assertThat(registradoPor.has("papel")).isFalse();
            assertThat(registradoPor.has("ativo")).isFalse();
            assertThat(registradoPor.has("senha")).isFalse();
        }

        @Test
        @DisplayName("totais calculados nao sao adicionados artificialmente a resposta")
        void respostNaoAdicionaTotaisCalculados() throws Exception {
            JsonNode criado = cadastrarRecebimento(maria.getId(), "2026-05-10",
                    item(macaxeira.getId(), 2.0), item(banana.getId(), 3.0));

            JsonNode entrega = getJson(URL + "/" + criado.get("id").asLong());

            assertThat(campos(entrega))
                    .containsExactlyInAnyOrder("id", "agricultor", "registradoPor", "dataEntrega", "itens");
            assertThat(entrega.has("totalKg")).isFalse();
            assertThat(entrega.has("valorTotal")).isFalse();
            assertThat(entrega.has("quantidadeTotalKg")).isFalse();
            assertThat(entrega.has("calcularTotalKg")).isFalse();
            assertThat(entrega.has("calcularValorTotal")).isFalse();
        }
    }

    // ------------------------------------------------------------ B. cadastro

    @Nested
    @DisplayName("Cadastro de recebimento")
    class Cadastro {

        @Test
        @DisplayName("cadastro valido retorna 201 e persiste o recebimento")
        void cadastroValidoRetorna201EPersiste() throws Exception {
            JsonNode criado = cadastrarRecebimento(maria.getId(), "2026-05-10",
                    item(macaxeira.getId(), 50.0));

            assertThat(criado.get("id").asLong()).isPositive();
            assertThat(criado.get("dataEntrega").asText()).isEqualTo("2026-05-10");
            assertThat(entregaAgricultorRepository.count()).isEqualTo(1);

            EntregaAgricultor salva = buscarEntrega(criado.get("id").asLong());
            assertThat(salva.getAgricultor().getId()).isEqualTo(maria.getId());
            assertThat(salva.getDataEntrega()).isEqualTo(LocalDate.of(2026, 5, 10));
            assertThat(salva.getRegistradoPor().getId()).isEqualTo(atendente.getId());
            assertThat(salva.getItens()).hasSize(1);
            assertThat(salva.getItens().get(0).getProduto().getId()).isEqualTo(macaxeira.getId());
            assertThat(salva.getItens().get(0).getQuantidadeKg()).isEqualByComparingTo("50.000");
            assertThat(salva.getItens().get(0).getPrecoPraticado()).isEqualByComparingTo("4.50");
        }

        @Test
        @DisplayName("preco praticado e congelado e nao muda com reajuste posterior do produto")
        void precoPraticadoCongeladoNoRegistro() throws Exception {
            JsonNode criado = cadastrarRecebimento(maria.getId(), "2026-05-10",
                    item(macaxeira.getId(), 10.0));

            macaxeira.setPrecoKg(BigDecimal.valueOf(99.9));
            produtoRepository.save(macaxeira);

            EntregaAgricultor salva = buscarEntrega(criado.get("id").asLong());
            assertThat(salva.getItens().get(0).getPrecoPraticado()).isEqualByComparingTo("4.50");
            assertThat(salva.calcularValorTotal()).isEqualByComparingTo("45.00");
        }

        @Test
        @DisplayName("registradoPor do payload e ignorado em favor do usuario autenticado")
        void registradoPorDoPayloadEhIgnorado() throws Exception {
            Map<String, Object> corpo = corpoComResponsavel(maria.getId(), "2026-05-10",
                    administrador.getId(), List.of(item(macaxeira.getId(), 10.0)));

            JsonNode criado = cadastrar(corpo, atendente);

            EntregaAgricultor salva = buscarEntrega(criado.get("id").asLong());
            assertThat(salva.getRegistradoPor().getId()).isEqualTo(atendente.getId());
            assertThat(salva.getRegistradoPor().getId()).isNotEqualTo(administrador.getId());
            assertThat(criado.get("registradoPor").get("id").asLong()).isEqualTo(atendente.getId());
        }

        @Test
        @DisplayName("cadastro sem registradoPor no payload usa o usuario autenticado")
        void cadastroSemRegistradoPorUsaUsuarioAutenticado() throws Exception {
            Map<String, Object> corpo = corpo(maria.getId(), "2026-05-10",
                    List.of(item(macaxeira.getId(), 10.0)));

            JsonNode criado = cadastrar(corpo, atendente);

            assertThat(criado.get("registradoPor").get("id").asLong()).isEqualTo(atendente.getId());
            assertThat(buscarEntrega(criado.get("id").asLong()).getRegistradoPor().getId())
                    .isEqualTo(atendente.getId());
        }

        @Test
        @DisplayName("registradoPor inexistente no payload e ignorado")
        void registradoPorInexistenteNoPayloadEhIgnorado() throws Exception {
            JsonNode criado = cadastrar(corpoComResponsavel(maria.getId(), "2026-05-10", 999999L,
                    List.of(item(macaxeira.getId(), 10.0))), atendente);

            assertThat(criado.get("registradoPor").get("id").asLong()).isEqualTo(atendente.getId());
            assertThat(buscarEntrega(criado.get("id").asLong()).getRegistradoPor().getId())
                    .isEqualTo(atendente.getId());
        }

        @Test
        @DisplayName("registradoPor inativo no payload e ignorado")
        void registradoPorInativoNoPayloadEhIgnorado() throws Exception {
            JsonNode criado = cadastrar(corpoComResponsavel(maria.getId(), "2026-05-10",
                    recebedorInativo.getId(), List.of(item(macaxeira.getId(), 10.0))), atendente);

            assertThat(criado.get("registradoPor").get("id").asLong()).isEqualTo(atendente.getId());
            assertThat(buscarEntrega(criado.get("id").asLong()).getRegistradoPor().getId())
                    .isEqualTo(atendente.getId());
        }

        @Test
        @DisplayName("resposta do cadastro expoe o usuario autenticado apenas com id, nome e cargo")
        void respostaDoCadastroExpoeFuncionarioResumido() throws Exception {
            JsonNode criado = cadastrarRecebimento(maria.getId(), "2026-05-10",
                    item(macaxeira.getId(), 10.0));
            JsonNode registradoPor = criado.get("registradoPor");

            assertThat(campos(registradoPor)).containsExactlyInAnyOrder("id", "nome", "cargo");
            assertThat(registradoPor.get("id").asLong()).isEqualTo(atendente.getId());
            assertThat(registradoPor.get("nome").asText()).isEqualTo("Atendente Entregas");
            assertThat(registradoPor.has("login")).isFalse();
            assertThat(registradoPor.has("papel")).isFalse();
            assertThat(registradoPor.has("ativo")).isFalse();
            assertThat(registradoPor.has("senha")).isFalse();
        }

        @Test
        @DisplayName("totais em kg e valor correspondem aos itens do recebimento")
        void totaisCorrespondemAosItens() throws Exception {
            JsonNode criado = cadastrarRecebimento(maria.getId(), "2026-05-10",
                    item(macaxeira.getId(), 50.0), item(banana.getId(), 10.0));

            EntregaAgricultor salva = buscarEntrega(criado.get("id").asLong());

            assertThat(salva.calcularTotalKg()).isEqualByComparingTo("60.000");
            // 50 * 4.5 + 10 * 3.2 = 225 + 32 = 257
            assertThat(salva.calcularValorTotal()).isEqualByComparingTo("257.00");
        }

        @Test
        @DisplayName("quantidades e valores usam precisao decimal sem residuos de ponto flutuante")
        void precisaoDecimalSemResiduosDePontoFlutuante() throws Exception {
            JsonNode criado = cadastrarRecebimento(maria.getId(), "2026-05-10",
                    item(macaxeira.getId(), 1.1), item(banana.getId(), 2.2));

            EntregaAgricultor salva = buscarEntrega(criado.get("id").asLong());

            assertThat(salva.calcularTotalKg()).isEqualByComparingTo("3.300");
            assertThat(salva.calcularValorTotal()).isEqualByComparingTo("11.99");
        }

        @Test
        @DisplayName("cadastro sem agricultor retorna 400")
        void cadastroSemAgricultorRetorna400() throws Exception {
            postar(corpo(null, "2026-05-10", List.of(item(macaxeira.getId(), 10.0))), atendente)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.mensagem", containsString("Informe o agricultor da entrega")));
        }

        @Test
        @DisplayName("cadastro sem data retorna 400")
        void cadastroSemDataRetorna400() throws Exception {
            postar(corpo(maria.getId(), null, List.of(item(macaxeira.getId(), 10.0))), atendente)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem", containsString("Informe a data da entrega")));
        }

        @Test
        @DisplayName("cadastro sem itens retorna 400")
        void cadastroSemItensRetorna400() throws Exception {
            postar(corpo(maria.getId(), "2026-05-10", List.of()), atendente)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem", containsString("A entrega deve conter pelo menos um item")));
        }

        @Test
        @DisplayName("item sem produto retorna 400")
        void itemSemProdutoRetorna400() throws Exception {
            postar(corpo(maria.getId(), "2026-05-10", List.of(item(null, 10.0))), atendente)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem", containsString("Selecione o produto de cada item")));
        }

        @Test
        @DisplayName("quantidade zero retorna 400")
        void quantidadeZeroRetorna400() throws Exception {
            postar(corpo(maria.getId(), "2026-05-10", List.of(item(macaxeira.getId(), 0.0))), atendente)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem", containsString("A quantidade de cada item deve ser maior que zero")));
        }

        @Test
        @DisplayName("quantidade negativa retorna 400")
        void quantidadeNegativaRetorna400() throws Exception {
            postar(corpo(maria.getId(), "2026-05-10", List.of(item(macaxeira.getId(), -1.0))), atendente)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem", containsString("A quantidade de cada item deve ser maior que zero")));
        }

        @Test
        @DisplayName("agricultor inexistente retorna 404")
        void agricultorInexistenteRetorna404() throws Exception {
            postar(corpo(999999L, "2026-05-10", List.of(item(macaxeira.getId(), 10.0))), atendente)
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.mensagem", containsString("Agricultor nao encontrado")));
        }

        @Test
        @DisplayName("produto inexistente retorna 404")
        void produtoInexistenteRetorna404() throws Exception {
            postar(corpo(maria.getId(), "2026-05-10", List.of(item(999999L, 10.0))), atendente)
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.mensagem", containsString("Produto nao encontrado")));
        }

        @Test
        @DisplayName("data futura e aceita, pois o backend nao valida esse limite")
        void dataFuturaEhAceita() throws Exception {
            cadastrarRecebimento(maria.getId(), LocalDate.now().plusYears(1).toString(),
                    item(macaxeira.getId(), 1.0));

            assertThat(entregaAgricultorRepository.count()).isEqualTo(1);
        }

        @Test
        @DisplayName("produto inativo e aceito se o id for enviado, pois o backend nao valida o vinculo")
        void produtoInativoEhAceito() throws Exception {
            macaxeira.setAtivo(false);
            produtoRepository.save(macaxeira);

            cadastrarRecebimento(maria.getId(), "2026-05-10", item(macaxeira.getId(), 1.0));

            assertThat(entregaAgricultorRepository.count()).isEqualTo(1);
        }

        @Test
        @DisplayName("payload da SPA com referencias apenas por id cria o recebimento")
        void payloadDaSpaComReferenciasPorId() throws Exception {
            Map<String, Object> corpo = new LinkedHashMap<>();
            corpo.put("agricultor", Map.of("id", maria.getId()));
            corpo.put("dataEntrega", "2026-05-10");
            corpo.put("itens", List.of(Map.of(
                    "produto", Map.of("id", macaxeira.getId()),
                    "quantidadeKg", 10.0)));

            JsonNode criado = cadastrar(corpo, atendente);

            assertThat(campos(criado))
                    .containsExactlyInAnyOrder("id", "agricultor", "registradoPor", "dataEntrega", "itens");
            assertThat(criado.get("agricultor").get("id").asLong()).isEqualTo(maria.getId());
            assertThat(criado.get("itens").get(0).get("produto").get("id").asLong())
                    .isEqualTo(macaxeira.getId());
            assertThat(criado.get("itens").get(0).get("quantidadeKg").asDouble()).isEqualTo(10.0);
            assertThat(criado.get("registradoPor").get("id").asLong()).isEqualTo(atendente.getId());
            assertThat(entregaAgricultorRepository.count()).isEqualTo(1);
        }

        @Test
        @DisplayName("propriedades internas da entidade enviadas no payload sao ignoradas")
        void propriedadesInternasDoPayloadSaoIgnoradas() throws Exception {
            Map<String, Object> itemComInternos = new LinkedHashMap<>();
            itemComInternos.put("id", 424242L);
            itemComInternos.put("produto", Map.of(
                    "id", macaxeira.getId(),
                    "nome", "Produto Adulterado",
                    "precoKg", 999.99,
                    "ativo", false));
            itemComInternos.put("quantidadeKg", 10.0);
            itemComInternos.put("precoPraticado", 999.99);

            Map<String, Object> corpo = new LinkedHashMap<>();
            corpo.put("id", 777L);
            corpo.put("agricultor", Map.of(
                    "id", maria.getId(),
                    "nome", "Agricultora Adulterada",
                    "cpf", "00000000000"));
            corpo.put("dataEntrega", "2026-05-10");
            corpo.put("itens", List.of(itemComInternos));
            corpo.put("registradoPor", Map.of("id", administrador.getId()));

            JsonNode criado = cadastrar(corpo, atendente);

            assertThat(criado.get("id").asLong()).isNotEqualTo(777L);
            assertThat(criado.get("agricultor").get("nome").asText()).isEqualTo("Maria da Silva");
            assertThat(criado.get("registradoPor").get("id").asLong()).isEqualTo(atendente.getId());
            assertThat(criado.get("itens").get(0).get("id").asLong()).isNotEqualTo(424242L);

            EntregaAgricultor salva = buscarEntrega(criado.get("id").asLong());
            assertThat(salva.getItens().get(0).getPrecoPraticado()).isEqualByComparingTo("4.50");
            assertThat(salva.getItens().get(0).getProduto().getNome()).isEqualTo("Macaxeira");
        }
    }

    // ------------------------------------------------------------ C. exclusao

    @Nested
    @DisplayName("Exclusao de recebimento")
    class Exclusao {

        @Test
        @DisplayName("exclusao valida retorna 204 e remove fisicamente o registro e os itens")
        void exclusaoValidaRetorna204ERemoveFisicamente() throws Exception {
            JsonNode criado = cadastrarRecebimento(maria.getId(), "2026-05-10",
                    item(macaxeira.getId(), 5.0), item(banana.getId(), 7.0));
            assertThat(entityManager.createQuery(
                    "select count(i) from ItemEntregaAgricultor i", Long.class).getSingleResult())
                    .isEqualTo(2L);

            mockMvc.perform(delete(URL + "/" + criado.get("id").asLong())
                            .header("Authorization", bearer(atendente)))
                    .andExpect(status().isNoContent());

            assertThat(entregaAgricultorRepository.findById(criado.get("id").asLong())).isEmpty();
            assertThat(entregaAgricultorRepository.count()).isZero();
            assertThat(entityManager.createQuery(
                    "select count(i) from ItemEntregaAgricultor i", Long.class).getSingleResult())
                    .isZero();
        }

        @Test
        @DisplayName("apos a exclusao o registro some da listagem e da consulta individual")
        void aposExclusaoSomeDasConsultas() throws Exception {
            JsonNode removida = cadastrarRecebimento(maria.getId(), "2026-05-10", item(macaxeira.getId(), 1.0));
            cadastrarRecebimento(maria.getId(), "2026-05-11", item(macaxeira.getId(), 2.0));

            mockMvc.perform(delete(URL + "/" + removida.get("id").asLong())
                    .header("Authorization", bearer(atendente))).andExpect(status().isNoContent());

            JsonNode lista = conteudo(getJson(URL));
            assertThat(lista).hasSize(1);
            assertThat(lista.get(0).get("id").asLong()).isNotEqualTo(removida.get("id").asLong());

            mockMvc.perform(get(URL + "/" + removida.get("id").asLong())
                            .header("Authorization", bearer(atendente)))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("exclusao de id inexistente retorna 404")
        void exclusaoDeIdInexistenteRetorna404() throws Exception {
            mockMvc.perform(delete(URL + "/999999").header("Authorization", bearer(atendente)))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.mensagem", containsString("Entrega nao encontrada")));
        }

        @Test
        @DisplayName("exclusao repetida retorna 404 na segunda tentativa")
        void exclusaoRepetidaRetorna404() throws Exception {
            JsonNode criado = cadastrarRecebimento(maria.getId(), "2026-05-10", item(macaxeira.getId(), 1.0));

            mockMvc.perform(delete(URL + "/" + criado.get("id").asLong())
                    .header("Authorization", bearer(atendente))).andExpect(status().isNoContent());

            mockMvc.perform(delete(URL + "/" + criado.get("id").asLong())
                    .header("Authorization", bearer(atendente))).andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("exclusao nao afeta outros recebimentos nem os cadastros relacionados")
        void exclusaoNaoAfetaOutrosRegistros() throws Exception {
            JsonNode removida = cadastrarRecebimento(maria.getId(), "2026-05-10", item(macaxeira.getId(), 1.0));
            JsonNode mantida = cadastrarRecebimento(joao.getId(), "2026-05-11", item(banana.getId(), 2.0));

            mockMvc.perform(delete(URL + "/" + removida.get("id").asLong())
                    .header("Authorization", bearer(atendente))).andExpect(status().isNoContent());

            assertThat(entregaAgricultorRepository.findById(mantida.get("id").asLong())).isPresent();
            assertThat(agricultorRepository.findById(maria.getId())).isPresent();
            assertThat(agricultorRepository.findById(joao.getId())).isPresent();
            assertThat(produtoRepository.findById(macaxeira.getId())).isPresent();
        }
    }

    // ------------------------------------------------- D. bloqueio periodo pago

    @Nested
    @DisplayName("Bloqueio de periodo pago")
    class PeriodoPago {

        private static final String MENSAGEM_MAIO_2026 =
                "O pagamento de 5/2026 deste agricultor ja foi autorizado. "
              + "As entregas do periodo nao podem mais ser alteradas.";

        @Test
        @DisplayName("inclusao em mes/ano pago retorna 400 com a mensagem atual")
        void inclusaoEmPeriodoPagoRetorna400() throws Exception {
            registrarPagamento(maria, 5, 2026);

            postar(corpo(maria.getId(), "2026-05-10", List.of(item(macaxeira.getId(), 1.0))), atendente)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.mensagem").value(MENSAGEM_MAIO_2026));

            assertThat(entregaAgricultorRepository.count()).isZero();
        }

        @Test
        @DisplayName("exclusao em mes/ano pago retorna 400 e mantem o registro")
        void exclusaoEmPeriodoPagoRetorna400() throws Exception {
            JsonNode criado = cadastrarRecebimento(maria.getId(), "2026-05-10",
                    item(macaxeira.getId(), 1.0));
            registrarPagamento(maria, 5, 2026);

            mockMvc.perform(delete(URL + "/" + criado.get("id").asLong())
                            .header("Authorization", bearer(atendente)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value(MENSAGEM_MAIO_2026));

            assertThat(entregaAgricultorRepository.findById(criado.get("id").asLong())).isPresent();
        }

        @Test
        @DisplayName("inclusao em outro mes nao pago do mesmo ano e permitida")
        void inclusaoEmOutroMesNaoPagoEhPermitida() throws Exception {
            registrarPagamento(maria, 5, 2026);

            cadastrarRecebimento(maria.getId(), "2026-06-10", item(macaxeira.getId(), 1.0));

            assertThat(entregaAgricultorRepository.count()).isEqualTo(1);
        }

        @Test
        @DisplayName("mesmo mes de outro ano nao pago e permitido")
        void mesmoMesDeOutroAnoEhPermitido() throws Exception {
            registrarPagamento(maria, 5, 2026);

            cadastrarRecebimento(maria.getId(), "2025-05-10", item(macaxeira.getId(), 1.0));

            assertThat(entregaAgricultorRepository.count()).isEqualTo(1);
        }

        @Test
        @DisplayName("exclusao em periodo nao pago e permitida mesmo havendo pagamento em outro mes")
        void exclusaoEmPeriodoNaoPagoEhPermitida() throws Exception {
            JsonNode criado = cadastrarRecebimento(maria.getId(), "2026-06-10",
                    item(macaxeira.getId(), 1.0));
            registrarPagamento(maria, 5, 2026);

            mockMvc.perform(delete(URL + "/" + criado.get("id").asLong())
                            .header("Authorization", bearer(atendente)))
                    .andExpect(status().isNoContent());

            assertThat(entregaAgricultorRepository.findById(criado.get("id").asLong())).isEmpty();
        }

        @Test
        @DisplayName("pagamento de um agricultor nao bloqueia recebimento de outro agricultor")
        void pagamentoDeUmAgricultorNaoBloqueiaOutro() throws Exception {
            registrarPagamento(maria, 5, 2026);

            cadastrarRecebimento(joao.getId(), "2026-05-10", item(macaxeira.getId(), 1.0));

            assertThat(entregaAgricultorRepository.count()).isEqualTo(1);
        }
    }

    // ---------------------------------------------------------- E. seguranca

    @Nested
    @DisplayName("Seguranca e autenticacao")
    class Seguranca {

        @Test
        @DisplayName("consulta sem token retorna 401")
        void consultaSemTokenRetorna401() throws Exception {
            mockMvc.perform(get(URL))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.mensagem").isNotEmpty());
        }

        @Test
        @DisplayName("cadastro sem token retorna 401")
        void cadastroSemTokenRetorna401() throws Exception {
            mockMvc.perform(post(URL)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(corpo(maria.getId(), "2026-05-10",
                                    List.of(item(macaxeira.getId(), 1.0))))))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("exclusao sem token retorna 401")
        void exclusaoSemTokenRetorna401() throws Exception {
            JsonNode criado = cadastrarRecebimento(maria.getId(), "2026-05-10", item(macaxeira.getId(), 1.0));

            mockMvc.perform(delete(URL + "/" + criado.get("id").asLong()))
                    .andExpect(status().isUnauthorized());

            assertThat(entregaAgricultorRepository.findById(criado.get("id").asLong())).isPresent();
        }

        @Test
        @DisplayName("usuario autenticado com papel FUNCIONARIO consulta e cadastra")
        void funcionarioConsultaECadastra() throws Exception {
            mockMvc.perform(get(URL).header("Authorization", bearer(atendente)))
                    .andExpect(status().isOk());

            cadastrarRecebimento(maria.getId(), "2026-05-10", item(macaxeira.getId(), 1.0));
        }

        @Test
        @DisplayName("exclusao nao exige papel de administrador, apenas autenticacao")
        void exclusaoNaoExigeAdministrador() throws Exception {
            JsonNode criado = cadastrarRecebimento(maria.getId(), "2026-05-10", item(macaxeira.getId(), 1.0));

            mockMvc.perform(delete(URL + "/" + criado.get("id").asLong())
                            .header("Authorization", bearer(atendente)))
                    .andExpect(status().isNoContent());
        }
    }

    // ------------------------------------- F. paginacao, filtros e ordenacao

    @Nested
    @DisplayName("Paginacao, filtros e ordenacao")
    class PaginacaoFiltrosOrdenacao {

        private void criarDozeRecebimentos() throws Exception {
            for (int dia = 1; dia <= 12; dia++) {
                cadastrarRecebimento(maria.getId(),
                        "2026-05-" + String.format("%02d", dia), item(macaxeira.getId(), dia));
            }
        }

        @Test
        @DisplayName("paginacao retorna envelope e calcula total de paginas")
        void paginacaoRetornaEnvelope() throws Exception {
            criarDozeRecebimentos();

            JsonNode primeira = getJson(URL + "?page=0&size=5");
            assertThat(conteudo(primeira)).hasSize(5);
            assertThat(primeira.get("page").asInt()).isZero();
            assertThat(primeira.get("size").asInt()).isEqualTo(5);
            assertThat(primeira.get("totalElements").asLong()).isEqualTo(12);
            assertThat(primeira.get("totalPages").asInt()).isEqualTo(3);
            assertThat(primeira.get("first").asBoolean()).isTrue();
            assertThat(primeira.get("last").asBoolean()).isFalse();

            JsonNode ultima = getJson(URL + "?page=2&size=5");
            assertThat(conteudo(ultima)).hasSize(2);
            assertThat(ultima.get("page").asInt()).isEqualTo(2);
            assertThat(ultima.get("last").asBoolean()).isTrue();
        }

        @Test
        @DisplayName("ordenacao padrao mantem dataEntrega DESC")
        void ordenacaoPadraoDataDesc() throws Exception {
            criarDozeRecebimentos();

            JsonNode primeira = conteudo(getJson(URL + "?page=0&size=5"));

            assertThat(primeira.get(0).get("dataEntrega").asText()).isEqualTo("2026-05-12");
        }

        @Test
        @DisplayName("ordenacao por nome do agricultor em ordem crescente")
        void ordenacaoPorAgricultorNome() throws Exception {
            cadastrarRecebimento(maria.getId(), "2026-05-10", item(macaxeira.getId(), 1.0));
            cadastrarRecebimento(joao.getId(), "2026-05-11", item(banana.getId(), 1.0));

            JsonNode lista = conteudo(getJson(URL + "?sort=agricultorNome&direction=ASC"));

            assertThat(lista.get(0).get("agricultor").get("nome").asText()).isEqualTo("Joao Souza");
            assertThat(lista.get(1).get("agricultor").get("nome").asText()).isEqualTo("Maria da Silva");
        }

        @Test
        @DisplayName("ordenacao por nome do responsavel")
        void ordenacaoPorRegistradoPorNome() throws Exception {
            cadastrarComo(recebedor, maria.getId(), "2026-05-10",
                    item(macaxeira.getId(), 1.0));
            cadastrarComo(administrador, maria.getId(), "2026-05-11",
                    item(macaxeira.getId(), 1.0));

            JsonNode lista = conteudo(getJson(URL + "?sort=registradoPorNome&direction=ASC"));

            assertThat(lista.get(0).get("registradoPor").get("nome").asText())
                    .isEqualTo("Administrador Entregas");
            assertThat(lista.get(1).get("registradoPor").get("nome").asText())
                    .isEqualTo("Recebedor Entregas");
        }

        @Test
        @DisplayName("filtro por periodo e inclusivo nas duas datas")
        void filtroPorPeriodoInclusivo() throws Exception {
            cadastrarRecebimento(maria.getId(), "2026-05-09", item(macaxeira.getId(), 1.0));
            cadastrarRecebimento(maria.getId(), "2026-05-10", item(macaxeira.getId(), 2.0));
            cadastrarRecebimento(maria.getId(), "2026-05-11", item(macaxeira.getId(), 3.0));

            JsonNode lista = conteudo(getJson(
                    URL + "?dataInicial=2026-05-10&dataFinal=2026-05-10"));

            assertThat(lista).hasSize(1);
            assertThat(lista.get(0).get("dataEntrega").asText()).isEqualTo("2026-05-10");
        }

        @Test
        @DisplayName("filtros de data inicial e final funcionam isoladamente")
        void filtrosDeDataIsolados() throws Exception {
            cadastrarRecebimento(maria.getId(), "2026-05-09", item(macaxeira.getId(), 1.0));
            cadastrarRecebimento(maria.getId(), "2026-05-10", item(macaxeira.getId(), 2.0));
            cadastrarRecebimento(maria.getId(), "2026-05-11", item(macaxeira.getId(), 3.0));

            assertThat(conteudo(getJson(URL + "?dataInicial=2026-05-10"))).hasSize(2);
            assertThat(conteudo(getJson(URL + "?dataFinal=2026-05-10"))).hasSize(2);
        }

        @Test
        @DisplayName("periodo combinado com agricultor")
        void periodoCombinadoComAgricultor() throws Exception {
            cadastrarRecebimento(maria.getId(), "2026-05-10", item(macaxeira.getId(), 1.0));
            cadastrarRecebimento(joao.getId(), "2026-05-10", item(banana.getId(), 1.0));
            cadastrarRecebimento(maria.getId(), "2026-06-10", item(macaxeira.getId(), 1.0));

            JsonNode lista = conteudo(getJson(URL + "?agricultorId=" + maria.getId()
                    + "&dataInicial=2026-05-01&dataFinal=2026-05-31"));

            assertThat(lista).hasSize(1);
            assertThat(lista.get(0).get("agricultor").get("id").asLong()).isEqualTo(maria.getId());
        }

        @Test
        @DisplayName("filtro por mes e ano retorna somente o periodo informado")
        void filtroPorMesEAno() throws Exception {
            cadastrarRecebimento(maria.getId(), "2026-04-30", item(macaxeira.getId(), 1.0));
            cadastrarRecebimento(maria.getId(), "2026-05-01", item(macaxeira.getId(), 2.0));
            cadastrarRecebimento(maria.getId(), "2026-05-31", item(macaxeira.getId(), 3.0));
            cadastrarRecebimento(maria.getId(), "2026-06-01", item(macaxeira.getId(), 4.0));

            JsonNode maio = conteudo(getJson(URL + "?mes=5&ano=2026"));

            assertThat(maio).hasSize(2);
            assertThat(maio.get(0).get("dataEntrega").asText()).isEqualTo("2026-05-31");
            assertThat(maio.get(1).get("dataEntrega").asText()).isEqualTo("2026-05-01");
        }

        @Test
        @DisplayName("filtro mensal combinado com pesquisa textual")
        void filtroMensalCombinadoComPesquisa() throws Exception {
            cadastrarRecebimento(maria.getId(), "2026-05-10", item(macaxeira.getId(), 1.0));
            cadastrarRecebimento(maria.getId(), "2026-06-10", item(macaxeira.getId(), 1.0));
            cadastrarRecebimento(joao.getId(), "2026-05-11", item(banana.getId(), 1.0));

            JsonNode lista = conteudo(getJson(URL + "?mes=5&ano=2026&q=Maria"));

            assertThat(lista).hasSize(1);
            assertThat(lista.get(0).get("agricultor").get("nome").asText()).isEqualTo("Maria da Silva");
            assertThat(lista.get(0).get("dataEntrega").asText()).isEqualTo("2026-05-10");
        }

        @Test
        @DisplayName("mes e ano validos sao obrigatorios juntos")
        void mesEAnoObrigatoriosJuntos() throws Exception {
            mockMvc.perform(get(URL + "?mes=5").header("Authorization", bearer(atendente)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem",
                            containsString("Informe mes e ano juntos")));

            mockMvc.perform(get(URL + "?mes=13&ano=2026").header("Authorization", bearer(atendente)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem", containsString("Mes invalido")));

            mockMvc.perform(get(URL + "?mes=5&ano=1999").header("Authorization", bearer(atendente)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem", containsString("Ano invalido")));
        }

        @Test
        @DisplayName("filtro sem resultado retorna content vazio")
        void filtroSemResultadoRetornaVazio() throws Exception {
            cadastrarRecebimento(maria.getId(), "2026-05-10", item(macaxeira.getId(), 1.0));

            JsonNode pagina = getJson(URL + "?dataInicial=2027-01-01&dataFinal=2027-01-31");

            assertThat(conteudo(pagina)).isEmpty();
            assertThat(pagina.get("totalElements").asLong()).isZero();
        }

        @Test
        @DisplayName("data inicial posterior a data final retorna 400")
        void periodoInvertidoRetorna400() throws Exception {
            mockMvc.perform(get(URL + "?dataInicial=2026-06-01&dataFinal=2026-05-01")
                            .header("Authorization", bearer(atendente)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem",
                            containsString("Data inicial nao pode ser posterior a data final")));
        }

        @Test
        @DisplayName("pesquisa por nome do agricultor")
        void pesquisaPorNomeDoAgricultor() throws Exception {
            cadastrarRecebimento(maria.getId(), "2026-05-10", item(macaxeira.getId(), 1.0));
            cadastrarRecebimento(joao.getId(), "2026-05-11", item(banana.getId(), 1.0));

            JsonNode lista = conteudo(getJson(URL + "?q=Maria"));

            assertThat(lista).hasSize(1);
            assertThat(lista.get(0).get("agricultor").get("nome").asText()).isEqualTo("Maria da Silva");
        }

        @Test
        @DisplayName("pesquisa por nome do agricultor ignora acentos e caixa")
        void pesquisaPorNomeDoAgricultorIgnoraAcentos() throws Exception {
            Agricultor jose = agricultorRepository.save(Agricultor.builder()
                    .nome("José Conceição").cpf("33344455566").numeroDap("DAP-JOSE")
                    .validadeDap(LocalDate.of(2030, 12, 31)).ativo(true).build());
            cadastrarRecebimento(jose.getId(), "2026-05-10", item(macaxeira.getId(), 1.0));
            cadastrarRecebimento(maria.getId(), "2026-05-11", item(banana.getId(), 1.0));

            JsonNode lista = conteudo(getJson(URL + "?q=jose conceicao"));

            assertThat(lista).hasSize(1);
            assertThat(lista.get(0).get("agricultor").get("nome").asText()).isEqualTo("José Conceição");
            assertThat(conteudo(getJson(URL + "?q=CONCEICAO"))).hasSize(1);
        }

        @Test
        @DisplayName("pesquisa por CPF e por DAP do agricultor")
        void pesquisaPorCpfEDap() throws Exception {
            cadastrarRecebimento(maria.getId(), "2026-05-10", item(macaxeira.getId(), 1.0));
            cadastrarRecebimento(joao.getId(), "2026-05-11", item(banana.getId(), 1.0));

            assertThat(conteudo(getJson(URL + "?q=11122233396"))).hasSize(1);
            assertThat(conteudo(getJson(URL + "?q=DAP-JOAO"))).hasSize(1);
        }

        @Test
        @DisplayName("pesquisa por nome do responsavel pelo recebimento")
        void pesquisaPorNomeDoResponsavel() throws Exception {
            cadastrarComo(recebedor, maria.getId(), "2026-05-10",
                    item(macaxeira.getId(), 1.0));
            cadastrarComo(administrador, joao.getId(), "2026-05-11",
                    item(banana.getId(), 1.0));

            JsonNode lista = conteudo(getJson(URL + "?q=Recebedor"));

            assertThat(lista).hasSize(1);
            assertThat(lista.get(0).get("registradoPor").get("nome").asText())
                    .isEqualTo("Recebedor Entregas");
        }

        @Test
        @DisplayName("pesquisa em branco nao filtra")
        void pesquisaEmBrancoNaoFiltra() throws Exception {
            cadastrarRecebimento(maria.getId(), "2026-05-10", item(macaxeira.getId(), 1.0));
            cadastrarRecebimento(joao.getId(), "2026-05-11", item(banana.getId(), 1.0));

            String resposta = mockMvc.perform(get(URL).param("q", "  ")
                            .header("Authorization", bearer(atendente)))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

            assertThat(conteudo(objectMapper.readTree(resposta))).hasSize(2);
        }

        @Test
        @DisplayName("parametros invalidos retornam 400")
        void parametrosInvalidosRetornam400() throws Exception {
            mockMvc.perform(get(URL + "?sort=inexistente").header("Authorization", bearer(atendente)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem", containsString("Campo de ordenacao invalido")));

            mockMvc.perform(get(URL + "?direction=BOOM").header("Authorization", bearer(atendente)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem", containsString("Parametro direction invalido")));

            mockMvc.perform(get(URL + "?page=-1").header("Authorization", bearer(atendente)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem", containsString("Parametro page nao pode ser negativo")));

            mockMvc.perform(get(URL + "?size=0").header("Authorization", bearer(atendente)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem", containsString("Parametro size deve ser maior que zero")));

            mockMvc.perform(get(URL + "?size=101").header("Authorization", bearer(atendente)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem", containsString("Parametro size nao pode ultrapassar")));
        }
    }

    // ------------------------------------------ G. opcoes de funcionarios

    @Nested
    @DisplayName("Selecao de funcionarios")
    class FuncionarioOpcoes {

        @Test
        @DisplayName("funcionario autenticado acessa as opcoes")
        void funcionarioAutenticadoAcessaOpcoes() throws Exception {
            JsonNode opcoes = getJson("/api/funcionarios/opcoes");

            assertThat(opcoes).hasSize(3);
            assertThat(opcoes.get(0).get("nome").asText()).isEqualTo("Administrador Entregas");
            assertThat(opcoes.get(1).get("nome").asText()).isEqualTo("Atendente Entregas");
            assertThat(opcoes.get(2).get("nome").asText()).isEqualTo("Recebedor Entregas");
        }

        @Test
        @DisplayName("opcoes expoem apenas id, nome e cargo")
        void opcoesExpoemApenasCamposMinimos() throws Exception {
            JsonNode opcao = getJson("/api/funcionarios/opcoes").get(0);

            assertThat(campos(opcao)).containsExactlyInAnyOrder("id", "nome", "cargo");
            assertThat(opcao.has("login")).isFalse();
            assertThat(opcao.has("papel")).isFalse();
            assertThat(opcao.has("senha")).isFalse();
            assertThat(opcao.has("ativo")).isFalse();
        }

        @Test
        @DisplayName("opcoes listam somente funcionarios ativos")
        void opcoesListamSomenteAtivos() throws Exception {
            JsonNode opcoes = getJson("/api/funcionarios/opcoes");

            for (JsonNode opcao : opcoes) {
                assertThat(opcao.get("id").asLong()).isNotEqualTo(recebedorInativo.getId());
            }
        }

        @Test
        @DisplayName("opcoes sem token retornam 401")
        void opcoesSemTokenRetornam401() throws Exception {
            mockMvc.perform(get("/api/funcionarios/opcoes"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("funcionario comum continua sem acesso ao modulo administrativo")
        void funcionarioComumSemAcessoAoModulo() throws Exception {
            mockMvc.perform(get("/api/funcionarios").header("Authorization", bearer(atendente)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("administrador acessa o modulo completo e as opcoes")
        void administradorAcessaModuloCompleto() throws Exception {
            mockMvc.perform(get("/api/funcionarios").header("Authorization", bearer(administrador)))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/funcionarios/opcoes").header("Authorization", bearer(administrador)))
                    .andExpect(status().isOk());
        }
    }
}
