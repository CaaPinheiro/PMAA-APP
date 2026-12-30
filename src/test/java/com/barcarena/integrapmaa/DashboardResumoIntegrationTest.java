package com.barcarena.integrapmaa;

import com.barcarena.integrapmaa.model.Agricultor;
import com.barcarena.integrapmaa.model.Beneficiario;
import com.barcarena.integrapmaa.model.EntregaAgricultor;
import com.barcarena.integrapmaa.model.EntregaCesta;
import com.barcarena.integrapmaa.model.Funcionario;
import com.barcarena.integrapmaa.model.ItemEntregaAgricultor;
import com.barcarena.integrapmaa.model.ItemEntregaCesta;
import com.barcarena.integrapmaa.model.Produto;
import com.barcarena.integrapmaa.model.enums.Papel;
import com.barcarena.integrapmaa.repository.AgricultorRepository;
import com.barcarena.integrapmaa.repository.BeneficiarioRepository;
import com.barcarena.integrapmaa.repository.EntregaAgricultorRepository;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Contrato do Dashboard: periodo padrao, filtros, indicadores e listas.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:integrapmaa-dashboard-test;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.abrir-navegador=false",
        "spring.main.headless=true"
})
@AutoConfigureMockMvc
class DashboardResumoIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private FuncionarioRepository funcionarioRepository;

    @Autowired
    private AgricultorRepository agricultorRepository;

    @Autowired
    private BeneficiarioRepository beneficiarioRepository;

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private EntregaAgricultorRepository entregaAgricultorRepository;

    @Autowired
    private EntregaCestaRepository entregaCestaRepository;

    private Funcionario administrador;
    private Produto produto;
    private Agricultor agricultor;
    private Beneficiario beneficiario;

    @BeforeEach
    void prepararCadastros() {
        entregaAgricultorRepository.deleteAll();
        entregaCestaRepository.deleteAll();
        agricultorRepository.deleteAll();
        beneficiarioRepository.deleteAll();
        produtoRepository.deleteAll();
        funcionarioRepository.deleteAll();

        administrador = funcionarioRepository.save(Funcionario.builder()
                .nome("Administrador Teste")
                .cargo("Administrador")
                .login("admin.dashboard")
                .senha("hash-irrelevante")
                .papel(Papel.ADMINISTRADOR)
                .ativo(true)
                .build());

        produto = criarProduto("Mandioca", BigDecimal.valueOf(5.0));
        agricultor = criarAgricultor("Agricultor Teste", "11111111111", "DAP-1");
        beneficiario = criarBeneficiario("Entidade Teste");
    }

    // ------------------------------------------------------- periodo padrao

    @Test
    void bancoSemMovimentacaoUsaMesCorrenteComIndicadoresZerados() throws Exception {
        JsonNode resumo = buscarResumo(null, null);

        assertPeriodo(resumo, LocalDate.now());
        assertEquals(0, resumo.get("entregasAgricultorMes").asInt());
        assertEquals(0, resumo.get("entregasCestaMes").asInt());
        assertEquals(0.0, resumo.get("quantidadeRecebidaKgMes").asDouble());
        assertEquals(0.0, resumo.get("valorRecebidoMes").asDouble());
        assertEquals(0.0, resumo.get("quantidadeDistribuidaKgMes").asDouble());
        assertEquals(0, resumo.get("agricultoresParticipantes").asInt());
        assertEquals(0, resumo.get("beneficiariosAtendidos").asInt());
        assertEquals(0, resumo.get("ultimosRecebidos").size());
        assertEquals(0, resumo.get("ultimosEntregues").size());
        assertTrue(resumo.get("informacoesIndisponiveis").isEmpty());
    }

    @Test
    void mesCorrenteComMovimentacaoRetornaTotaisDoPeriodo() throws Exception {
        registrarRecebimento(agricultor, LocalDate.now(), 100.0, 5.0);
        registrarEntrega(beneficiario, LocalDate.now(), 60.0, 2);

        JsonNode resumo = buscarResumo(null, null);

        assertPeriodo(resumo, LocalDate.now());
        assertEquals(1, resumo.get("entregasAgricultorMes").asInt());
        assertEquals(1, resumo.get("entregasCestaMes").asInt());
        assertEquals(100.0, resumo.get("quantidadeRecebidaKgMes").asDouble());
        assertEquals(500.0, resumo.get("valorRecebidoMes").asDouble());
        assertEquals(60.0, resumo.get("quantidadeDistribuidaKgMes").asDouble());
        assertEquals(1, resumo.get("agricultoresParticipantes").asInt());
        assertEquals(1, resumo.get("beneficiariosAtendidos").asInt());
        assertEquals(1, resumo.get("ultimosRecebidos").size());
        assertEquals(1, resumo.get("ultimosEntregues").size());
        assertEquals("Agricultor Teste", resumo.get("ultimosRecebidos").get(0).get("nome").asText());
        assertEquals("Entidade Teste", resumo.get("ultimosEntregues").get(0).get("nome").asText());
        assertEquals(100.0, resumo.get("ultimosRecebidos").get(0).get("kg").asDouble());
        assertTrue(resumo.get("informacoesIndisponiveis").isEmpty());
    }

    @Test
    void movimentacaoNoMesCorrenteTemPrioridadeSobreDataFutura() throws Exception {
        registrarRecebimento(agricultor, LocalDate.now(), 10.0, 5.0);
        registrarEntrega(beneficiario, LocalDate.now().plusMonths(1), 20.0, 1);

        JsonNode resumo = buscarResumo(null, null);

        assertPeriodo(resumo, LocalDate.now());
        assertEquals(10.0, resumo.get("quantidadeRecebidaKgMes").asDouble());
        assertEquals(0.0, resumo.get("quantidadeDistribuidaKgMes").asDouble());
        assertEquals(0, resumo.get("entregasCestaMes").asInt());
    }

    @Test
    void mesCorrenteSemMovimentacaoUsaMesAnterior() throws Exception {
        LocalDate anterior = LocalDate.now().minusMonths(1);
        registrarRecebimento(agricultor, anterior, 50.0, 5.0);
        registrarEntrega(beneficiario, anterior, 30.0, 1);

        JsonNode resumo = buscarResumo(null, null);

        assertPeriodo(resumo, anterior);
        assertEquals(50.0, resumo.get("quantidadeRecebidaKgMes").asDouble());
        assertEquals(30.0, resumo.get("quantidadeDistribuidaKgMes").asDouble());
        assertEquals(1, resumo.get("ultimosRecebidos").size());
        assertEquals(1, resumo.get("ultimosEntregues").size());
    }

    @Test
    void historicoUsaMesDaEntregaQuandoElaEhMaisRecente() throws Exception {
        registrarRecebimento(agricultor, LocalDate.now().minusMonths(3), 10.0, 5.0);
        registrarEntrega(beneficiario, LocalDate.now().minusMonths(2), 20.0, 1);

        JsonNode resumo = buscarResumo(null, null);

        assertPeriodo(resumo, LocalDate.now().minusMonths(2));
        assertEquals(0.0, resumo.get("quantidadeRecebidaKgMes").asDouble());
        assertEquals(20.0, resumo.get("quantidadeDistribuidaKgMes").asDouble());
        assertEquals(0, resumo.get("agricultoresParticipantes").asInt());
        assertEquals(1, resumo.get("beneficiariosAtendidos").asInt());
    }

    @Test
    void historicoUsaMesDoRecebimentoQuandoEleEhMaisRecente() throws Exception {
        registrarEntrega(beneficiario, LocalDate.now().minusMonths(3), 20.0, 1);
        registrarRecebimento(agricultor, LocalDate.now().minusMonths(2), 10.0, 5.0);

        JsonNode resumo = buscarResumo(null, null);

        assertPeriodo(resumo, LocalDate.now().minusMonths(2));
        assertEquals(10.0, resumo.get("quantidadeRecebidaKgMes").asDouble());
        assertEquals(0.0, resumo.get("quantidadeDistribuidaKgMes").asDouble());
    }

    // ------------------------------------------------------ periodo informado

    @Test
    void periodoInformadoManualmenteNaoAplicaFallback() throws Exception {
        LocalDate anterior = LocalDate.now().minusMonths(1);
        registrarRecebimento(agricultor, LocalDate.now(), 100.0, 5.0);
        registrarRecebimento(agricultor, anterior, 40.0, 5.0);

        JsonNode resumo = buscarResumo(anterior.getMonthValue(), anterior.getYear());

        assertPeriodo(resumo, anterior);
        assertEquals(40.0, resumo.get("quantidadeRecebidaKgMes").asDouble());
        assertEquals(1, resumo.get("entregasAgricultorMes").asInt());
    }

    @Test
    void periodoSemMovimentacaoInformadoRetornaZerosEListasVazias() throws Exception {
        registrarRecebimento(agricultor, LocalDate.now(), 100.0, 5.0);

        LocalDate semMovimento = LocalDate.now().minusMonths(1);
        JsonNode resumo = buscarResumo(semMovimento.getMonthValue(), semMovimento.getYear());

        assertPeriodo(resumo, semMovimento);
        assertEquals(0.0, resumo.get("quantidadeRecebidaKgMes").asDouble());
        assertEquals(0, resumo.get("entregasAgricultorMes").asInt());
        assertEquals(0, resumo.get("ultimosRecebidos").size());
        assertEquals(0, resumo.get("ultimosEntregues").size());
    }

    @Test
    void mesInvalidoRetorna400() throws Exception {
        mockMvc.perform(get("/api/relatorios/resumo")
                        .header("Authorization", autorizacao())
                        .param("mes", "13")
                        .param("ano", "2026"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Mes invalido: 13"));

        mockMvc.perform(get("/api/relatorios/resumo")
                        .header("Authorization", autorizacao())
                        .param("mes", "0")
                        .param("ano", "2026"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Mes invalido: 0"));
    }

    @Test
    void anoInvalidoRetorna400() throws Exception {
        mockMvc.perform(get("/api/relatorios/resumo")
                        .header("Authorization", autorizacao())
                        .param("mes", "8")
                        .param("ano", "1999"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Ano invalido: 1999"));

        mockMvc.perform(get("/api/relatorios/resumo")
                        .header("Authorization", autorizacao())
                        .param("mes", "8")
                        .param("ano", "2101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Ano invalido: 2101"));
    }

    @Test
    void apenasMesInformadoRetorna400() throws Exception {
        mockMvc.perform(get("/api/relatorios/resumo")
                        .header("Authorization", autorizacao())
                        .param("mes", "8"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Informe mes e ano juntos, ou nenhum dos dois"));
    }

    @Test
    void apenasAnoInformadoRetorna400() throws Exception {
        mockMvc.perform(get("/api/relatorios/resumo")
                        .header("Authorization", autorizacao())
                        .param("ano", "2026"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Informe mes e ano juntos, ou nenhum dos dois"));
    }

    @Test
    void valorNaoNumericoRetorna400() throws Exception {
        mockMvc.perform(get("/api/relatorios/resumo")
                        .header("Authorization", autorizacao())
                        .param("mes", "abc")
                        .param("ano", "2026"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Parametro invalido: mes"));

        mockMvc.perform(get("/api/relatorios/resumo")
                        .header("Authorization", autorizacao())
                        .param("mes", "8")
                        .param("ano", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Parametro invalido: ano"));
    }

    // ------------------------------------------------- contagens distintas

    @Test
    void agricultoresParticipantesContaRegistrosDistintos() throws Exception {
        Agricultor outro = criarAgricultor("Outro Agricultor", "22222222222", "DAP-2");
        registrarRecebimento(agricultor, LocalDate.now(), 10.0, 5.0);
        registrarRecebimento(agricultor, LocalDate.now(), 20.0, 5.0);
        registrarRecebimento(outro, LocalDate.now(), 30.0, 5.0);

        JsonNode resumo = buscarResumo(null, null);

        assertEquals(2, resumo.get("agricultoresParticipantes").asInt());
        assertEquals(3, resumo.get("entregasAgricultorMes").asInt());
    }

    @Test
    void beneficiariosAtendidosContaRegistrosDistintos() throws Exception {
        Beneficiario outro = criarBeneficiario("Outra Entidade");
        registrarEntrega(beneficiario, LocalDate.now(), 10.0, 1);
        registrarEntrega(beneficiario, LocalDate.now(), 20.0, 1);
        registrarEntrega(outro, LocalDate.now(), 30.0, 1);

        JsonNode resumo = buscarResumo(null, null);

        assertEquals(2, resumo.get("beneficiariosAtendidos").asInt());
        assertEquals(3, resumo.get("entregasCestaMes").asInt());
    }

    // ----------------------------------------------------- ultimos registros

    @Test
    void ultimosLancamentosSaoLimitadosACinco() throws Exception {
        for (int dia = 1; dia <= 6; dia++) {
            registrarRecebimento(agricultor, LocalDate.now().withDayOfMonth(dia), dia * 10.0, 5.0);
            registrarEntrega(beneficiario, LocalDate.now().withDayOfMonth(dia), dia * 5.0, 1);
        }

        JsonNode resumo = buscarResumo(null, null);

        assertEquals(5, resumo.get("ultimosRecebidos").size());
        assertEquals(5, resumo.get("ultimosEntregues").size());
    }

    @Test
    void ultimosLancamentosSaoOrdenadosPorDataEIdDecrescente() throws Exception {
        LocalDate diaUm = LocalDate.now().withDayOfMonth(1);
        LocalDate diaSeis = LocalDate.now().withDayOfMonth(6);

        registrarRecebimento(agricultor, diaUm, 10.0, 5.0);
        registrarRecebimento(agricultor, diaSeis, 20.0, 5.0);
        EntregaAgricultor ultimoRecebimento = registrarRecebimento(agricultor, diaSeis, 30.0, 5.0);

        registrarEntrega(beneficiario, diaUm, 5.0, 1);
        registrarEntrega(beneficiario, diaSeis, 10.0, 1);
        EntregaCesta ultimaEntrega = registrarEntrega(beneficiario, diaSeis, 15.0, 1);

        JsonNode resumo = buscarResumo(null, null);

        JsonNode recebidos = resumo.get("ultimosRecebidos");
        assertEquals(ultimoRecebimento.getId().longValue(), recebidos.get(0).get("id").asLong());
        assertEquals(diaSeis.toString(), recebidos.get(0).get("data").asText());
        assertEquals(diaSeis.toString(), recebidos.get(1).get("data").asText());
        assertEquals(diaUm.toString(), recebidos.get(2).get("data").asText());
        assertDatasNaoCrescentes(recebidos);

        JsonNode entregues = resumo.get("ultimosEntregues");
        assertEquals(ultimaEntrega.getId().longValue(), entregues.get(0).get("id").asLong());
        assertEquals(diaSeis.toString(), entregues.get(0).get("data").asText());
        assertDatasNaoCrescentes(entregues);
    }

    // ------------------------------------------------------ compatibilidade

    @Test
    void camposAntigosContinuamDisponiveis() throws Exception {
        JsonNode resumo = buscarResumo(null, null);

        for (String campo : List.of(
                "mes", "ano", "agricultoresAtivos", "beneficiariosAtivos", "produtosAtivos",
                "dapsVencidas", "entregasAgricultorMes", "entregasCestaMes",
                "quantidadeRecebidaKgMes", "valorRecebidoMes", "quantidadeDistribuidaKgMes")) {
            assertTrue(resumo.has(campo), "Campo antigo ausente: " + campo);
        }
        for (String campo : List.of(
                "agricultoresParticipantes", "beneficiariosAtendidos",
                "ultimosRecebidos", "ultimosEntregues", "informacoesIndisponiveis")) {
            assertTrue(resumo.has(campo), "Campo novo ausente: " + campo);
        }
    }

    @Test
    void valorRecebidoPreservaPrecoPraticadoNaEntrega() throws Exception {
        registrarRecebimento(agricultor, LocalDate.now(), 10.0, 5.0);

        produto.setPrecoKg(BigDecimal.valueOf(50.0));
        produtoRepository.save(produto);

        JsonNode resumo = buscarResumo(null, null);

        assertEquals(50.0, resumo.get("valorRecebidoMes").asDouble());
    }

    @Test
    void totaisDoResumoConferemComOsRelatorios() throws Exception {
        Agricultor outro = criarAgricultor("Outro Agricultor", "33333333333", "DAP-3");
        Beneficiario outra = criarBeneficiario("Outra Entidade");

        registrarRecebimento(agricultor, LocalDate.now(), 1.111, 3.333);
        registrarRecebimento(agricultor, LocalDate.now(), 2.222, 3.333);
        registrarRecebimento(outro, LocalDate.now(), 0.333, 3.333);

        registrarEntrega(beneficiario, LocalDate.now(), 1.111, 1);
        registrarEntrega(beneficiario, LocalDate.now(), 0.005, 1);
        registrarEntrega(outra, LocalDate.now(), 2.222, 1);

        int mes = LocalDate.now().getMonthValue();
        int ano = LocalDate.now().getYear();

        JsonNode resumo = buscarResumo(mes, ano);
        JsonNode relatorioRecebimentos = getJson("/api/relatorios/entregas-agricultores", mes, ano);
        JsonNode relatorioEntregas = getJson("/api/relatorios/distribuicao-cestas", mes, ano);

        assertNumerosIguais(relatorioRecebimentos.get("quantidadeTotalKg"),
                resumo.get("quantidadeRecebidaKgMes"));
        assertNumerosIguais(relatorioRecebimentos.get("valorTotalGeral"),
                resumo.get("valorRecebidoMes"));
        assertEquals(relatorioRecebimentos.get("totalEntregas").asInt(),
                resumo.get("entregasAgricultorMes").asInt());
        assertEquals(relatorioRecebimentos.get("totalAgricultores").asInt(),
                resumo.get("agricultoresParticipantes").asInt());

        assertNumerosIguais(relatorioEntregas.get("quantidadeTotalKg"),
                resumo.get("quantidadeDistribuidaKgMes"));
        assertEquals(relatorioEntregas.get("totalEntregas").asInt(),
                resumo.get("entregasCestaMes").asInt());
        assertEquals(relatorioEntregas.get("totalBeneficiarios").asInt(),
                resumo.get("beneficiariosAtendidos").asInt());
    }

    @Test
    void anosDoRelatorioListamSomenteAnosComRecebimentos() throws Exception {
        registrarRecebimento(agricultor, LocalDate.of(2024, 5, 10), 1.0, 5.0);
        registrarRecebimento(agricultor, LocalDate.of(2024, 8, 10), 2.0, 5.0);
        registrarRecebimento(agricultor, LocalDate.of(2026, 2, 10), 3.0, 5.0);

        MvcResult resultado = mockMvc.perform(get("/api/relatorios/entregas-agricultores/anos")
                        .header("Authorization", autorizacao()))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode anos = objectMapper.readTree(resultado.getResponse().getContentAsString());

        assertEquals(2, anos.size());
        assertEquals(2026, anos.get(0).asInt());
        assertEquals(2024, anos.get(1).asInt());
    }

    @Test
    void anosDoRelatorioFicamVaziosSemRecebimentos() throws Exception {
        mockMvc.perform(get("/api/relatorios/entregas-agricultores/anos")
                        .header("Authorization", autorizacao()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void anosDoDashboardIncluemRecebimentosEEntregas() throws Exception {
        registrarRecebimento(agricultor, LocalDate.of(2024, 5, 10), 1.0, 5.0);
        registrarEntrega(beneficiario, LocalDate.of(2025, 3, 10), 2.0, 1);
        registrarEntrega(beneficiario, LocalDate.of(2025, 7, 10), 1.0, 1);

        MvcResult resultado = mockMvc.perform(get("/api/relatorios/anos")
                        .header("Authorization", autorizacao()))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode anos = objectMapper.readTree(resultado.getResponse().getContentAsString());

        assertEquals(2, anos.size());
        assertEquals(2025, anos.get(0).asInt());
        assertEquals(2024, anos.get(1).asInt());
    }

    @Test
    void anosDoDashboardFicamVaziosSemMovimentacao() throws Exception {
        mockMvc.perform(get("/api/relatorios/anos")
                        .header("Authorization", autorizacao()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    // -------------------------------------------------------------- helpers

    private JsonNode buscarResumo(Integer mes, Integer ano) throws Exception {
        var request = get("/api/relatorios/resumo").header("Authorization", autorizacao());
        if (mes != null) request.param("mes", String.valueOf(mes));
        if (ano != null) request.param("ano", String.valueOf(ano));

        MvcResult resultado = mockMvc.perform(request)
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(resultado.getResponse().getContentAsString());
    }

    private JsonNode getJson(String caminho, int mes, int ano) throws Exception {
        MvcResult resultado = mockMvc.perform(get(caminho)
                        .header("Authorization", autorizacao())
                        .param("mes", String.valueOf(mes))
                        .param("ano", String.valueOf(ano)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(resultado.getResponse().getContentAsString());
    }

    private void assertPeriodo(JsonNode resumo, LocalDate referencia) {
        assertEquals(referencia.getMonthValue(), resumo.get("mes").asInt());
        assertEquals(referencia.getYear(), resumo.get("ano").asInt());
    }

    private void assertNumerosIguais(JsonNode esperado, JsonNode atual) {
        assertEquals(0, esperado.decimalValue().compareTo(atual.decimalValue()),
                "Esperado " + esperado + " mas foi " + atual);
    }

    private void assertDatasNaoCrescentes(JsonNode lancamentos) {
        LocalDate anterior = null;
        for (JsonNode lancamento : lancamentos) {
            LocalDate data = LocalDate.parse(lancamento.get("data").asText());
            if (anterior != null) {
                assertTrue(!data.isAfter(anterior), "Datas fora de ordem: " + anterior + " antes de " + data);
            }
            anterior = data;
        }
    }

    private String autorizacao() {
        return "Bearer " + jwtService.gerarToken(
                administrador.getLogin(), administrador.getPapel().name(),
                administrador.getId(), administrador.getVersaoSessao());
    }

    private Produto criarProduto(String nome, BigDecimal precoKg) {
        return produtoRepository.save(Produto.builder()
                .nome(nome)
                .precoKg(precoKg)
                .ativo(true)
                .build());
    }

    private Agricultor criarAgricultor(String nome, String cpf, String numeroDap) {
        return agricultorRepository.save(Agricultor.builder()
                .nome(nome)
                .cpf(cpf)
                .numeroDap(numeroDap)
                .validadeDap(LocalDate.now().plusYears(1))
                .ativo(true)
                .build());
    }

    private Beneficiario criarBeneficiario(String nome) {
        return beneficiarioRepository.save(Beneficiario.builder()
                .nome(nome)
                .responsavel("Responsavel Teste")
                .ativo(true)
                .build());
    }

    private EntregaAgricultor registrarRecebimento(Agricultor agricultor, LocalDate data,
                                                   double quantidadeKg, double precoPraticado) {
        EntregaAgricultor entrega = EntregaAgricultor.builder()
                .agricultor(agricultor)
                .registradoPor(administrador)
                .dataEntrega(data)
                .build();

        ItemEntregaAgricultor item = new ItemEntregaAgricultor();
        item.setProduto(produto);
        item.setQuantidadeKg(BigDecimal.valueOf(quantidadeKg));
        item.setPrecoPraticado(BigDecimal.valueOf(precoPraticado));
        item.setEntregaAgricultor(entrega);
        entrega.getItens().add(item);

        return entregaAgricultorRepository.save(entrega);
    }

    private EntregaCesta registrarEntrega(Beneficiario beneficiario, LocalDate data,
                                          double quantidadeKg, int quantidadeCestas) {
        EntregaCesta entrega = EntregaCesta.builder()
                .beneficiario(beneficiario)
                .registradoPor(administrador)
                .dataEntrega(data)
                .quantidadeCestas(quantidadeCestas)
                .build();

        ItemEntregaCesta item = new ItemEntregaCesta();
        item.setProduto(produto);
        item.setQuantidadeKg(BigDecimal.valueOf(quantidadeKg));
        item.setEntregaCesta(entrega);
        entrega.getItens().add(item);

        return entregaCestaRepository.save(entrega);
    }
}
