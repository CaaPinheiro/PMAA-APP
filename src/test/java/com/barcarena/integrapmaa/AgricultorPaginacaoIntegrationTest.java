package com.barcarena.integrapmaa;

import com.barcarena.integrapmaa.model.Agricultor;
import com.barcarena.integrapmaa.model.Endereco;
import com.barcarena.integrapmaa.model.Funcionario;
import com.barcarena.integrapmaa.model.Produto;
import com.barcarena.integrapmaa.model.enums.Papel;
import com.barcarena.integrapmaa.repository.AgricultorRepository;
import com.barcarena.integrapmaa.repository.FuncionarioRepository;
import com.barcarena.integrapmaa.repository.ProdutoRepository;
import com.barcarena.integrapmaa.security.JwtService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:agricultor-paginacao;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.abrir-navegador=false",
        "spring.main.headless=true"
})
@AutoConfigureMockMvc
class AgricultorPaginacaoIntegrationTest {

    private static final String URL = "/api/agricultores";
    private static final String PAGINADO = URL;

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
    private PasswordEncoder passwordEncoder;
    @Autowired
    private JwtService jwtService;

    private Funcionario funcionario;
    private Produto macaxeira;

    private Agricultor ana;
    private Agricultor bruno;
    private Agricultor carla;
    private Agricultor diegoInativo;
    private Agricultor evaInativo;

    @BeforeEach
    void prepararCenario() {
        agricultorRepository.deleteAll();
        produtoRepository.deleteAll();
        funcionarioRepository.deleteAll();

        funcionario = funcionarioRepository.save(Funcionario.builder()
                .nome("Atendente").cargo("Atendente").login("atendente.paginacao")
                .senha(passwordEncoder.encode("senha123")).papel(Papel.FUNCIONARIO).ativo(true).build());

        macaxeira = produtoRepository.save(Produto.builder().nome("Macaxeira").precoKg(BigDecimal.valueOf(4.5)).ativo(true).build());

        ana = criar("Ana Maria", "11111111111", "DAP-100", "Blumenau", "SC", "2027-01-01", true);
        bruno = criar("Bruno Maria", "22222222222", "DAP-200", "Blumenau", "SC", "2028-01-01", true);
        carla = criar("Carla Souza", "33333333333", "DAP-300", "Barcarena", "PA", "2026-01-01", true);
        diegoInativo = criar("Diego Lima", "44444444444", "DAP-400", "Abaetetuba", "PA", "2025-01-01", false);
        evaInativo = criar("Eva Maria", "55555555555", "DAP-500", "Blumenau", "SC", "2025-06-01", false);

        ana.setProdutosFornecidos(new LinkedHashSet<>(List.of(macaxeira)));
        agricultorRepository.save(ana);
    }

    private Agricultor criar(String nome, String cpf, String dap, String cidade, String uf,
                             String validade, boolean ativo) {
        return agricultorRepository.save(Agricultor.builder()
                .nome(nome).cpf(cpf).numeroDap(dap).validadeDap(LocalDate.parse(validade))
                .endereco(Endereco.builder().cidade(cidade).uf(uf).build())
                .ativo(ativo).build());
    }

    private String bearer() {
        return "Bearer " + jwtService.gerarToken(
                funcionario.getLogin(), funcionario.getPapel().name(),
                funcionario.getId(), funcionario.getVersaoSessao());
    }

    private JsonNode consultar(String queryString) throws Exception {
        String resposta = mockMvc.perform(get(PAGINADO + queryString).header("Authorization", bearer()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return objectMapper.readTree(resposta);
    }

    private List<String> nomes(JsonNode pagina) {
        List<String> nomes = new ArrayList<>();
        pagina.get("content").forEach(item -> nomes.add(item.get("nome").asText()));
        return nomes;
    }

    @Nested
    @DisplayName("Pesquisa textual")
    class PesquisaTextual {

        @Test
        @DisplayName("pesquisa por nome parcial")
        void pesquisaPorNomeParcial() throws Exception {
            JsonNode pagina = consultar("?q=Maria");
            assertThat(nomes(pagina)).containsExactly("Ana Maria", "Bruno Maria");
            assertThat(pagina.get("totalElements").asLong()).isEqualTo(2);
        }

        @Test
        @DisplayName("pesquisa por nome sem distincao de caixa")
        void pesquisaSemDistincaoDeCaixa() throws Exception {
            assertThat(nomes(consultar("?q=maria"))).containsExactly("Ana Maria", "Bruno Maria");
            assertThat(nomes(consultar("?q=MARIA"))).containsExactly("Ana Maria", "Bruno Maria");
        }

        @Test
        @DisplayName("pesquisa por CPF com pontuacao")
        void pesquisaPorCpfComPontuacao() throws Exception {
            JsonNode pagina = consultar("?q=111.111.111-11");
            assertThat(nomes(pagina)).containsExactly("Ana Maria");
        }

        @Test
        @DisplayName("pesquisa por CPF sem pontuacao")
        void pesquisaPorCpfSemPontuacao() throws Exception {
            JsonNode pagina = consultar("?q=11111111111");
            assertThat(nomes(pagina)).containsExactly("Ana Maria");
        }

        @Test
        @DisplayName("pesquisa por DAP parcial")
        void pesquisaPorDapParcial() throws Exception {
            JsonNode pagina = consultar("?q=DAP-3");
            assertThat(nomes(pagina)).containsExactly("Carla Souza");
        }

        @Test
        @DisplayName("pesquisa por nome ignora acentos e caixa")
        void pesquisaPorNomeIgnoraAcentos() throws Exception {
            criar("José Conceição", "66666666666", "DAP-600", "Barcarena", "PA", "2029-01-01", true);

            assertThat(nomes(consultar("?q=jose conceicao"))).containsExactly("José Conceição");
            assertThat(nomes(consultar("?q=JOSÉ"))).containsExactly("José Conceição");
            assertThat(nomes(consultar("?q=conceicao"))).containsExactly("José Conceição");
        }

        @Test
        @DisplayName("pesquisa sem resultados retorna pagina vazia")
        void pesquisaSemResultados() throws Exception {
            JsonNode pagina = consultar("?q=inexistente");
            assertThat(nomes(pagina)).isEmpty();
            assertThat(pagina.get("totalElements").asLong()).isZero();
            assertThat(pagina.get("totalPages").asInt()).isZero();
        }

        @Test
        @DisplayName("pesquisa vazia nao aplica filtro textual")
        void pesquisaVaziaNaoFiltra() throws Exception {
            assertThat(nomes(consultar("?q="))).containsExactly("Ana Maria", "Bruno Maria", "Carla Souza");
        }
    }

    @Nested
    @DisplayName("Ordenacao")
    class Ordenacao {

        @Test
        @DisplayName("ordenacao crescente por nome")
        void ordenacaoCrescentePorNome() throws Exception {
            assertThat(nomes(consultar("?sort=nome&direction=ASC")))
                    .containsExactly("Ana Maria", "Bruno Maria", "Carla Souza");
        }

        @Test
        @DisplayName("ordenacao decrescente por nome")
        void ordenacaoDecrescentePorNome() throws Exception {
            assertThat(nomes(consultar("?sort=nome&direction=DESC")))
                    .containsExactly("Carla Souza", "Bruno Maria", "Ana Maria");
        }

        @Test
        @DisplayName("campos de ordenacao removidos nao sao aceitos")
        void camposRemovidosNaoSaoAceitos() throws Exception {
            for (String campo : List.of("cpf", "numeroDap", "validadeDap", "cidade", "municipio", "uf")) {
                mockMvc.perform(get(PAGINADO + "?sort=" + campo).header("Authorization", bearer()))
                        .andExpect(status().isBadRequest())
                        .andExpect(jsonPath("$.status").value(400));
            }
        }

        @Test
        @DisplayName("direcao invalida retorna 400")
        void direcaoInvalidaRetorna400() throws Exception {
            mockMvc.perform(get(PAGINADO + "?sort=nome&direction=UP").header("Authorization", bearer()))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400));
        }

    }

    @Nested
    @DisplayName("Paginacao")
    class Paginacao {

        @Test
        @DisplayName("primeira pagina")
        void primeiraPagina() throws Exception {
            JsonNode pagina = consultar("?page=0&size=2");
            assertThat(pagina.get("content")).hasSize(2);
            assertThat(pagina.get("page").asInt()).isZero();
            assertThat(pagina.get("size").asInt()).isEqualTo(2);
            assertThat(pagina.get("totalElements").asLong()).isEqualTo(3);
            assertThat(pagina.get("totalPages").asInt()).isEqualTo(2);
            assertThat(pagina.get("first").asBoolean()).isTrue();
            assertThat(pagina.get("last").asBoolean()).isFalse();
        }

        @Test
        @DisplayName("pagina seguinte e ultima pagina")
        void paginaSeguinteEUltima() throws Exception {
            JsonNode pagina = consultar("?page=1&size=2");
            assertThat(pagina.get("content")).hasSize(1);
            assertThat(pagina.get("first").asBoolean()).isFalse();
            assertThat(pagina.get("last").asBoolean()).isTrue();
        }

        @Test
        @DisplayName("pagina sem resultados retorna conteudo vazio")
        void paginaSemResultados() throws Exception {
            JsonNode pagina = consultar("?page=5&size=2");
            assertThat(pagina.get("content")).isEmpty();
            assertThat(pagina.get("totalElements").asLong()).isEqualTo(3);
        }

        @Test
        @DisplayName("size padrao e 10")
        void sizePadrao() throws Exception {
            JsonNode pagina = consultar("");
            assertThat(pagina.get("size").asInt()).isEqualTo(10);
            assertThat(pagina.get("content")).hasSize(3);
        }

        @Test
        @DisplayName("size maximo permitido e 100")
        void sizeMaximoPermitido() throws Exception {
            JsonNode pagina = consultar("?size=100");
            assertThat(pagina.get("size").asInt()).isEqualTo(100);
        }

        @Test
        @DisplayName("size acima do limite retorna 400")
        void sizeAcimaDoLimiteRetorna400() throws Exception {
            mockMvc.perform(get(PAGINADO + "?size=101").header("Authorization", bearer()))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("page negativo retorna 400")
        void pageNegativoRetorna400() throws Exception {
            mockMvc.perform(get(PAGINADO + "?page=-1").header("Authorization", bearer()))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("size zero ou negativo retorna 400")
        void sizeInvalidoRetorna400() throws Exception {
            mockMvc.perform(get(PAGINADO + "?size=0").header("Authorization", bearer()))
                    .andExpect(status().isBadRequest());
            mockMvc.perform(get(PAGINADO + "?size=-1").header("Authorization", bearer()))
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("Compatibilidade")
    class Compatibilidade {

        @Test
        @DisplayName("endpoint oficial retorna objeto paginado somente com ativos")
        void endpointOficialRetornaObjetoPaginado() throws Exception {
            mockMvc.perform(get(URL).header("Authorization", bearer()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content").isArray())
                    .andExpect(jsonPath("$.content.length()").value(3))
                    .andExpect(jsonPath("$.content[0].id").isNumber())
                    .andExpect(jsonPath("$.page").value(0))
                    .andExpect(jsonPath("$.size").value(10))
                    .andExpect(jsonPath("$.totalElements").value(3));
        }

        @Test
        @DisplayName("consulta paginada retorna DTOs e apenas ativos")
        void paginadoRetornaDtosAtivos() throws Exception {
            JsonNode pagina = consultar("");
            assertThat(nomes(pagina)).containsExactly("Ana Maria", "Bruno Maria", "Carla Souza");
            assertThat(nomes(pagina)).doesNotContain("Diego Lima", "Eva Maria");
            JsonNode primeiro = pagina.get("content").get(0);
            assertThat(primeiro.has("produtosRemovidos")).isFalse();
            assertThat(primeiro.get("cpf").asText()).isEqualTo("11111111111");
        }

        @Test
        @DisplayName("consulta paginada preserva produtos vinculados no DTO")
        void paginadoPreservaProdutos() throws Exception {
            JsonNode pagina = consultar("?q=Ana");
            JsonNode produto = pagina.get("content").get(0).get("produtosFornecidos").get(0);
            assertThat(produto.get("id").asLong()).isEqualTo(macaxeira.getId());
            assertThat(produto.get("nome").asText()).isEqualTo("Macaxeira");
        }

        @Test
        @DisplayName("consulta individual continua permitindo agricultor inativo")
        void individualPermiteInativo() throws Exception {
            mockMvc.perform(get(URL + "/" + diegoInativo.getId()).header("Authorization", bearer()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.ativo").value(false));
        }
    }
}
