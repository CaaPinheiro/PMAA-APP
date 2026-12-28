package com.barcarena.integrapmaa;

import com.barcarena.integrapmaa.model.Beneficiario;
import com.barcarena.integrapmaa.model.EntregaCesta;
import com.barcarena.integrapmaa.model.Funcionario;
import com.barcarena.integrapmaa.model.ItemEntregaCesta;
import com.barcarena.integrapmaa.model.Produto;
import com.barcarena.integrapmaa.model.enums.Papel;
import com.barcarena.integrapmaa.repository.BeneficiarioRepository;
import com.barcarena.integrapmaa.repository.EntregaCestaRepository;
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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:entrega-cesta-api-caracterizacao;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.abrir-navegador=false",
        "spring.main.headless=true"
})
@AutoConfigureMockMvc
class EntregaCestaApiCaracterizacaoTest {

    private static final String URL = "/api/entregas-cesta";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private BeneficiarioRepository beneficiarioRepository;

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private FuncionarioRepository funcionarioRepository;

    @Autowired
    private EntregaCestaRepository entregaRepository;

    private Funcionario funcionario;
    private Beneficiario beneficiario;
    private Produto arroz;
    private Produto feijao;

    @BeforeEach
    void preparar() {
        entregaRepository.deleteAll();
        beneficiarioRepository.deleteAll();
        produtoRepository.deleteAll();
        funcionarioRepository.deleteAll();

        funcionario = funcionarioRepository.save(Funcionario.builder()
                .nome("Funcionário Entrega")
                .cargo("Atendente")
                .login("funcionario.entrega.cesta")
                .senha("hash-irrelevante")
                .papel(Papel.FUNCIONARIO)
                .ativo(true)
                .build());
        beneficiario = beneficiarioRepository.save(Beneficiario.builder()
                .nome("Entidade Ativa")
                .responsavel("Responsável Teste")
                .ativo(true)
                .build());
        arroz = criarProduto("Arroz", true);
        feijao = criarProduto("Feijão", true);
    }

    @Test
    void cadastroComBeneficiarioEProdutosAtivosFunciona() throws Exception {
        mockMvc.perform(post(URL).header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(payload(beneficiario.getId(), arroz.getId()))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.beneficiario.ativo").value(true))
                .andExpect(jsonPath("$.itens[0].produto.ativo").value(true));

        assertThat(entregaRepository.count()).isEqualTo(1);
    }

    @Test
    void quantidadeNulaZeroOuNegativaRetorna400ESemPersistirEntrega() throws Exception {
        Map<String, Object> semCampoQuantidade = payload(beneficiario.getId(), arroz.getId());
        semCampoQuantidade.remove("quantidadeCestas");
        assertQuantidadeInvalida(
                semCampoQuantidade, "Informe a quantidade de cestas");

        Map<String, Object> semQuantidade = payload(beneficiario.getId(), arroz.getId());
        semQuantidade.put("quantidadeCestas", null);
        assertQuantidadeInvalida(semQuantidade, "Informe a quantidade de cestas");

        Map<String, Object> quantidadeZero = payload(beneficiario.getId(), arroz.getId());
        quantidadeZero.put("quantidadeCestas", 0);
        assertQuantidadeInvalida(
                quantidadeZero, "A quantidade de cestas deve ser maior que zero");

        Map<String, Object> quantidadeNegativa = payload(beneficiario.getId(), arroz.getId());
        quantidadeNegativa.put("quantidadeCestas", -1);
        assertQuantidadeInvalida(
                quantidadeNegativa, "A quantidade de cestas deve ser maior que zero");
    }

    @Test
    void aceitaQuantidadeUmPositivaELimiteDoInteiro() throws Exception {
        assertQuantidadeValida(1);
        assertQuantidadeValida(25);
        assertQuantidadeValida(Integer.MAX_VALUE);

        assertThat(entregaRepository.count()).isEqualTo(3);
    }

    @Test
    void quantidadeFracionadaRetorna400ESemPersistirEntrega() throws Exception {
        for (String valor : new String[]{"1.5", "1.9"}) {
            Map<String, Object> requisicao = payload(beneficiario.getId(), arroz.getId());
            requisicao.put("quantidadeCestas", new BigDecimal(valor));
            assertQuantidadeInvalida(
                    requisicao, "A quantidade de cestas deve ser um numero inteiro");
        }
        assertThat(entregaRepository.count()).isZero();
    }

    @Test
    void quantidadeAcimaDoLimiteDoInteiroRetorna400ESemPersistirEntrega() throws Exception {
        Map<String, Object> requisicao = payload(beneficiario.getId(), arroz.getId());
        requisicao.put("quantidadeCestas", new BigDecimal("2147483648"));
        assertQuantidadeInvalida(
                requisicao, "A quantidade de cestas nao pode ultrapassar " + Integer.MAX_VALUE);
    }

    @Test
    void aceitaRepresentacoesDecimaisIntegraisENotacaoCientifica() throws Exception {
        assertQuantidadeDecimalValida(new BigDecimal("1.0"), 1);
        assertQuantidadeDecimalValida(new BigDecimal("1e3"), 1000);

        assertThat(entregaRepository.count()).isEqualTo(2);
    }

    @Test
    void dataNulaOuFuturaRetorna400ESemPersistirEntrega() throws Exception {
        Map<String, Object> semData = payload(beneficiario.getId(), arroz.getId());
        semData.put("dataEntrega", null);
        assertDataInvalida(semData, "Informe a data da entrega");

        Map<String, Object> dataFutura = payload(beneficiario.getId(), arroz.getId());
        dataFutura.put("dataEntrega", LocalDate.now().plusDays(1).toString());
        assertDataInvalida(dataFutura, "A data da entrega nao pode ser futura");

        assertThat(entregaRepository.count()).isZero();
    }

    @Test
    void aceitaDataPassadaEDataAtual() throws Exception {
        assertDataValida(LocalDate.now().minusDays(1));
        assertDataValida(LocalDate.now());

        assertThat(entregaRepository.count()).isEqualTo(2);
    }

    @Test
    void cadastroComBeneficiarioInativoRetorna400ESemPersistirEntrega() throws Exception {
        beneficiario.setAtivo(false);
        beneficiarioRepository.save(beneficiario);

        mockMvc.perform(post(URL).header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(payload(beneficiario.getId(), arroz.getId()))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value(
                        "Não é possível registrar a entrega: o beneficiário está inativo."));

        assertThat(entregaRepository.count()).isZero();
    }

    @Test
    void cadastroComProdutoInativoRetorna400ESemPersistirEntrega() throws Exception {
        arroz.setAtivo(false);
        produtoRepository.save(arroz);

        mockMvc.perform(post(URL).header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(payload(beneficiario.getId(), arroz.getId()))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value(
                        "Não é possível registrar a entrega: o produto Arroz está inativo."));

        assertThat(entregaRepository.count()).isZero();
    }

    @Test
    void cadastroComVariosProdutosRejeitaEntregaSeUmEstiverInativo() throws Exception {
        feijao.setAtivo(false);
        produtoRepository.save(feijao);

        mockMvc.perform(post(URL).header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(payload(beneficiario.getId(), arroz.getId(), feijao.getId()))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value(
                        "Não é possível registrar a entrega: o produto Feijão está inativo."));

        assertThat(entregaRepository.count()).isZero();
    }

    @Test
    void cadastroComProdutoInexistenteMantemResposta404() throws Exception {
        mockMvc.perform(post(URL).header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(payload(beneficiario.getId(), 999999L))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensagem").value("Produto nao encontrado: 999999"));

        assertThat(entregaRepository.count()).isZero();
    }

    @Test
    void consultaDeEntregaAntigaComBeneficiarioInativoContinuaFuncionando() throws Exception {
        EntregaCesta entrega = salvarEntregaExistente(beneficiario, arroz);
        beneficiario.setAtivo(false);
        beneficiarioRepository.save(beneficiario);

        mockMvc.perform(get(URL + "/" + entrega.getId()).header("Authorization", bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.beneficiario.ativo").value(false))
                .andExpect(jsonPath("$.itens[0].produto.ativo").value(true));
    }

    @Test
    void consultaDeEntregaAntigaComProdutoInativoContinuaFuncionando() throws Exception {
        EntregaCesta entrega = salvarEntregaExistente(beneficiario, arroz);
        arroz.setAtivo(false);
        produtoRepository.save(arroz);

        String resposta = mockMvc.perform(get(URL + "/" + entrega.getId()).header("Authorization", bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.beneficiario.ativo").value(true))
                .andExpect(jsonPath("$.itens[0].produto.ativo").value(false))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        JsonNode consultada = objectMapper.readTree(resposta);
        assertThat(consultada.get("id").asLong()).isEqualTo(entrega.getId());
        assertThat(entregaRepository.count()).isEqualTo(1);
    }

    @Test
    void listagemRetornaResumoOrdenadoEFiltraPorBeneficiario() throws Exception {
        Beneficiario outroBeneficiario = beneficiarioRepository.save(Beneficiario.builder()
                .nome("Outra Entidade")
                .responsavel("Outra Responsável")
                .ativo(true)
                .build());
        EntregaCesta anterior = salvarEntregaExistente(
                beneficiario, arroz, LocalDate.now().minusDays(1), "1.250");
        EntregaCesta mesmaDataPrimeira = salvarEntregaExistente(
                beneficiario, arroz, LocalDate.now(), "1.000", "2.500");
        EntregaCesta mesmaDataSegunda = salvarEntregaExistente(
                outroBeneficiario, feijao, LocalDate.now(), "4.000");

        String resposta = mockMvc.perform(get(URL).header("Authorization", bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(true))
                .andExpect(jsonPath("$.content[0].id").value(mesmaDataSegunda.getId()))
                .andExpect(jsonPath("$.content[1].id").value(mesmaDataPrimeira.getId()))
                .andExpect(jsonPath("$.content[2].id").value(anterior.getId()))
                .andExpect(jsonPath("$.content[1].beneficiario.nome").value("Entidade Ativa"))
                .andExpect(jsonPath("$.content[1].beneficiario.responsavel").value("Responsável Teste"))
                .andExpect(jsonPath("$.content[1].registradoPor.nome").value("Funcionário Entrega"))
                .andExpect(jsonPath("$.content[1].quantidadeItens").value(2))
                .andExpect(jsonPath("$.content[1].totalKg").value(3.5))
                .andExpect(jsonPath("$.content[1].itens").doesNotExist())
                .andExpect(jsonPath("$.content[1].beneficiario.publicoAtendido").doesNotExist())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(objectMapper.readTree(resposta).get("content")).hasSize(3);
        mockMvc.perform(get(URL).param("beneficiarioId", beneficiario.getId().toString())
                        .header("Authorization", bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].id").value(mesmaDataPrimeira.getId()))
                .andExpect(jsonPath("$.content[1].id").value(anterior.getId()));
    }

    @Test
    void detalhamentoContinuaRetornandoItensEProdutoDoBeneficiario() throws Exception {
        EntregaCesta entrega = salvarEntregaExistente(
                beneficiario, arroz, LocalDate.now(), "1.250", "2.500");

        mockMvc.perform(get(URL + "/" + entrega.getId()).header("Authorization", bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.beneficiario.nome").value("Entidade Ativa"))
                .andExpect(jsonPath("$.beneficiario.responsavel").value("Responsável Teste"))
                .andExpect(jsonPath("$.itens.length()").value(2))
                .andExpect(jsonPath("$.itens[0].produto.nome").value("Arroz"));
    }

    @Test
    void detalhamentoExpoeContratoDoComprovanteSemDadosInternos() throws Exception {
        EntregaCesta entrega = salvarEntregaExistente(
                beneficiario, arroz, LocalDate.now(), "1.250");

        String resposta = mockMvc.perform(get(URL + "/" + entrega.getId()).header("Authorization", bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(entrega.getId()))
                .andExpect(jsonPath("$.quantidadeCestas").value(1))
                .andExpect(jsonPath("$.itens[0].id").isNumber())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        JsonNode detalhe = objectMapper.readTree(resposta);
        assertThat(campos(detalhe)).containsExactlyInAnyOrder(
                "id", "beneficiario", "registradoPor", "dataEntrega", "quantidadeCestas", "itens");

        JsonNode beneficiarioJson = detalhe.get("beneficiario");
        assertThat(campos(beneficiarioJson))
                .containsExactlyInAnyOrder("id", "nome", "responsavel", "ativo");

        JsonNode registradoPor = detalhe.get("registradoPor");
        assertThat(campos(registradoPor)).containsExactlyInAnyOrder("id", "nome", "cargo");
        assertThat(registradoPor.has("senha")).isFalse();
        assertThat(registradoPor.has("versaoSessao")).isFalse();
        assertThat(registradoPor.has("login")).isFalse();
        assertThat(registradoPor.has("papel")).isFalse();
        assertThat(registradoPor.has("administrador")).isFalse();

        JsonNode item = detalhe.get("itens").get(0);
        assertThat(campos(item)).containsExactlyInAnyOrder("id", "produto", "quantidadeKg");
        assertThat(item.has("entregaCesta")).isFalse();
        assertThat(campos(item.get("produto")))
                .containsExactlyInAnyOrder("id", "nome", "ativo");
        assertThat(item.get("produto").has("precoKg")).isFalse();
    }

    @Test
    void cadastroRetornaDetalhamentoSemDadosInternos() throws Exception {
        String resposta = mockMvc.perform(post(URL).header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(payload(beneficiario.getId(), arroz.getId()))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        JsonNode criada = objectMapper.readTree(resposta);
        assertThat(criada.get("id").asLong()).isPositive();
        assertThat(campos(criada)).containsExactlyInAnyOrder(
                "id", "beneficiario", "registradoPor", "dataEntrega", "quantidadeCestas", "itens");
        assertThat(criada.get("beneficiario").get("nome").asText()).isEqualTo("Entidade Ativa");
        assertThat(criada.get("registradoPor").get("nome").asText()).isEqualTo("Funcionário Entrega");
        assertThat(criada.get("registradoPor").has("senha")).isFalse();
        assertThat(criada.get("registradoPor").has("versaoSessao")).isFalse();
        assertThat(criada.get("itens")).hasSize(1);
        assertThat(criada.get("itens").get(0).has("entregaCesta")).isFalse();
        assertThat(criada.get("itens").get(0).get("produto").has("precoKg")).isFalse();
    }

    @Test
    void listagemPaginadaRetornaPaginasSemDuplicidadeEAggregaTotais() throws Exception {
        List<Long> ids = new ArrayList<>();
        for (int indice = 0; indice < 50; indice++) {
            ids.add(salvarEntregaExistente(
                    beneficiario, arroz, LocalDate.now().minusDays(indice), "1.000").getId());
        }

        String primeira = mockMvc.perform(get(URL).header("Authorization", bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalElements").value(50))
                .andExpect(jsonPath("$.totalPages").value(5))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(false))
                .andExpect(jsonPath("$.content.length()").value(10))
                .andExpect(jsonPath("$.content[0].quantidadeItens").value(1))
                .andExpect(jsonPath("$.content[0].totalKg").value(1.0))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String segunda = mockMvc.perform(get(URL).param("page", "1")
                        .header("Authorization", bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.first").value(false))
                .andExpect(jsonPath("$.last").value(false))
                .andExpect(jsonPath("$.content.length()").value(10))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        mockMvc.perform(get(URL).param("page", "4").header("Authorization", bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(10))
                .andExpect(jsonPath("$.last").value(true));
        mockMvc.perform(get(URL).param("page", "5").header("Authorization", bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(50))
                .andExpect(jsonPath("$.totalPages").value(5));

        List<Long> primeiraPaginaIds = idsDaPagina(primeira);
        List<Long> segundaPaginaIds = idsDaPagina(segunda);
        assertThat(primeiraPaginaIds).doesNotContainAnyElementsOf(segundaPaginaIds);
        assertThat(primeiraPaginaIds).containsExactlyElementsOf(ids.subList(0, 10));
        assertThat(segundaPaginaIds).containsExactlyElementsOf(ids.subList(10, 20));

        mockMvc.perform(get(URL).param("size", "100").header("Authorization", bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(100))
                .andExpect(jsonPath("$.content.length()").value(50));
        mockMvc.perform(get(URL).param("size", "101").header("Authorization", bearer()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Parametro size nao pode ultrapassar 100"));
        mockMvc.perform(get(URL).param("size", "0").header("Authorization", bearer()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Parametro size deve ser maior que zero"));
        mockMvc.perform(get(URL).param("page", "-1").header("Authorization", bearer()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Parametro page nao pode ser negativo"));
    }

    @Test
    void buscaIgnoraDiacriticosECombinaComFiltroPorBeneficiario() throws Exception {
        Beneficiario outroBeneficiario = beneficiarioRepository.save(Beneficiario.builder()
                .nome("Outra Entidade")
                .responsavel("Outra Pessoa")
                .ativo(true)
                .build());
        salvarEntregaExistente(beneficiario, arroz);
        salvarEntregaExistente(outroBeneficiario, feijao);

        mockMvc.perform(get(URL).param("q", "responsavel teste")
                        .header("Authorization", bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].beneficiario.nome").value("Entidade Ativa"));
        mockMvc.perform(get(URL).param("q", "RESPONSAVEL TESTE")
                        .param("beneficiarioId", outroBeneficiario.getId().toString())
                        .header("Authorization", bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalPages").value(0));
    }

    @Test
    void cadastroComBeneficiarioInexistenteRetorna404SemPersistir() throws Exception {
        mockMvc.perform(post(URL).header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(payload(999999L, arroz.getId()))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensagem").value("Beneficiario nao encontrado"));

        assertThat(entregaRepository.count()).isZero();
    }

    @Test
    void cadastroComItensInvalidosRetorna400SemPersistir() throws Exception {
        assertItemInvalido(List.of(), "A cesta deve conter pelo menos um item");

        Map<String, Object> itemSemProduto = new java.util.LinkedHashMap<>();
        itemSemProduto.put("quantidadeKg", 1.0);
        assertItemInvalido(List.of(itemSemProduto), "Selecione o produto de cada item");

        Map<String, Object> itemSemQuantidade = new java.util.LinkedHashMap<>();
        itemSemQuantidade.put("produto", Map.of("id", arroz.getId()));
        assertItemInvalido(List.of(itemSemQuantidade),
                "A quantidade de cada item deve ser maior que zero");

        assertItemInvalido(List.of(Map.of(
                "produto", Map.of("id", arroz.getId()),
                "quantidadeKg", 0)), "A quantidade de cada item deve ser maior que zero");

        assertItemInvalido(List.of(Map.of(
                "produto", Map.of("id", arroz.getId()),
                "quantidadeKg", -2)), "A quantidade de cada item deve ser maior que zero");

        assertThat(entregaRepository.count()).isZero();
    }

    @Test
    void responsavelEhObtidoDaSessaoAutenticadaENaoDoPayload() throws Exception {
        Funcionario outro = funcionarioRepository.save(Funcionario.builder()
                .nome("Outro Funcionario")
                .cargo("Cargo")
                .login("outro.funcionario.entrega")
                .senha("hash-irrelevante")
                .papel(Papel.ADMINISTRADOR)
                .ativo(true)
                .build());

        Map<String, Object> requisicao = payload(beneficiario.getId(), arroz.getId());
        requisicao.put("registradoPor", Map.of("id", outro.getId(), "nome", "Outro Funcionario"));
        requisicao.put("funcionarioId", outro.getId());
        requisicao.put("responsavel", Map.of("id", outro.getId()));

        JsonNode criada = objectMapper.readTree(mockMvc.perform(post(URL).header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(requisicao)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));

        assertThat(criada.get("registradoPor").get("id").asLong()).isEqualTo(funcionario.getId());
        assertThat(criada.get("registradoPor").get("nome").asText()).isEqualTo("Funcionário Entrega");
        EntregaCesta persistida = entregaRepository.findById(criada.get("id").asLong()).orElseThrow();
        assertThat(persistida.getRegistradoPor().getId()).isEqualTo(funcionario.getId());
    }

    @Test
    void cadastroUtilizaApenasOsIdsDosObjetosAninhados() throws Exception {
        Map<String, Object> requisicao = payload(beneficiario.getId(), arroz.getId());
        requisicao.put("beneficiario", Map.of(
                "id", beneficiario.getId(),
                "nome", "Nome Adulterado",
                "ativo", false));
        requisicao.put("itens", List.of(Map.of(
                "produto", Map.of(
                        "id", arroz.getId(),
                        "nome", "Produto Adulterado",
                        "precoKg", 999.99,
                        "ativo", false),
                "quantidadeKg", 2.0)));

        JsonNode criada = objectMapper.readTree(mockMvc.perform(post(URL).header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(requisicao)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));

        assertThat(criada.get("beneficiario").get("nome").asText()).isEqualTo("Entidade Ativa");
        assertThat(criada.get("itens").get(0).get("produto").get("nome").asText()).isEqualTo("Arroz");
        assertThat(criada.get("itens").get(0).get("produto").get("ativo").asBoolean()).isTrue();
    }

    private void assertItemInvalido(List<Map<String, Object>> itens, String mensagem) throws Exception {
        Map<String, Object> requisicao = payload(beneficiario.getId(), arroz.getId());
        requisicao.put("itens", itens);

        mockMvc.perform(post(URL).header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(requisicao)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value(mensagem));

        assertThat(entregaRepository.count()).isZero();
    }

    private List<Long> idsDaPagina(String resposta) throws Exception {
        List<Long> ids = new ArrayList<>();
        objectMapper.readTree(resposta).get("content").forEach(entrega -> ids.add(entrega.get("id").asLong()));
        return ids;
    }

    private List<String> campos(JsonNode node) {
        List<String> nomes = new ArrayList<>();
        Iterator<String> iterator = node.fieldNames();
        iterator.forEachRemaining(nomes::add);
        return nomes;
    }

    private Produto criarProduto(String nome, boolean ativo) {
        return produtoRepository.save(Produto.builder()
                .nome(nome)
                .precoKg(new BigDecimal("5.00"))
                .ativo(ativo)
                .build());
    }

    private EntregaCesta salvarEntregaExistente(Beneficiario entidade, Produto produto) {
        return salvarEntregaExistente(entidade, produto, LocalDate.now(), "2.000");
    }

    private EntregaCesta salvarEntregaExistente(Beneficiario entidade,
                                                Produto produto,
                                                LocalDate dataEntrega,
                                                String... quantidadesKg) {
        EntregaCesta entrega = EntregaCesta.builder()
                .beneficiario(entidade)
                .registradoPor(funcionario)
                .dataEntrega(dataEntrega)
                .quantidadeCestas(1)
                .build();
        for (String quantidadeKg : quantidadesKg) {
            ItemEntregaCesta item = new ItemEntregaCesta();
            item.setProduto(produto);
            item.setQuantidadeKg(new BigDecimal(quantidadeKg));
            item.setEntregaCesta(entrega);
            entrega.getItens().add(item);
        }
        return entregaRepository.save(entrega);
    }

    private Map<String, Object> payload(Long beneficiarioId, Long... produtoIds) {
        List<Map<String, Object>> itens = new ArrayList<>();
        for (Long produtoId : produtoIds) {
            itens.add(Map.of(
                    "produto", Map.of("id", produtoId),
                    "quantidadeKg", 2.0));
        }
        return new java.util.LinkedHashMap<>(Map.of(
                "beneficiario", Map.of("id", beneficiarioId),
                "dataEntrega", LocalDate.now().toString(),
                "quantidadeCestas", 1,
                "itens", itens));
    }

    private void assertQuantidadeInvalida(Map<String, Object> requisicao, String mensagem)
            throws Exception {
        mockMvc.perform(post(URL).header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(requisicao)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value(mensagem));

        assertThat(entregaRepository.count()).isZero();
    }

    private void assertQuantidadeValida(int quantidade) throws Exception {
        Map<String, Object> requisicao = payload(beneficiario.getId(), arroz.getId());
        requisicao.put("quantidadeCestas", quantidade);

        mockMvc.perform(post(URL).header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(requisicao)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.quantidadeCestas").value(quantidade));
    }

    private void assertQuantidadeDecimalValida(BigDecimal quantidade, int esperado) throws Exception {
        Map<String, Object> requisicao = payload(beneficiario.getId(), arroz.getId());
        requisicao.put("quantidadeCestas", quantidade);

        mockMvc.perform(post(URL).header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(requisicao)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.quantidadeCestas").value(esperado));
    }

    private void assertDataInvalida(Map<String, Object> requisicao, String mensagem)
            throws Exception {
        mockMvc.perform(post(URL).header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(requisicao)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value(mensagem));

        assertThat(entregaRepository.count()).isZero();
    }

    private void assertDataValida(LocalDate dataEntrega) throws Exception {
        Map<String, Object> requisicao = payload(beneficiario.getId(), arroz.getId());
        requisicao.put("dataEntrega", dataEntrega.toString());

        mockMvc.perform(post(URL).header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(requisicao)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dataEntrega").value(dataEntrega.toString()));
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
