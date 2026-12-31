package com.barcarena.integrapmaa;

import com.barcarena.integrapmaa.dto.EntregaAgricultorCriacaoDTO;
import com.barcarena.integrapmaa.dto.ProdutoReferenciaDTO;
import com.barcarena.integrapmaa.model.Agricultor;
import com.barcarena.integrapmaa.model.Funcionario;
import com.barcarena.integrapmaa.model.Pagamento;
import com.barcarena.integrapmaa.model.Produto;
import com.barcarena.integrapmaa.model.enums.Papel;
import com.barcarena.integrapmaa.repository.AgricultorRepository;
import com.barcarena.integrapmaa.repository.EntregaAgricultorRepository;
import com.barcarena.integrapmaa.repository.FuncionarioRepository;
import com.barcarena.integrapmaa.repository.PagamentoRepository;
import com.barcarena.integrapmaa.repository.ProdutoRepository;
import com.barcarena.integrapmaa.security.JwtService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.barcarena.integrapmaa.service.EntregaAgricultorService;
import com.barcarena.integrapmaa.service.PagamentoService;
import com.barcarena.integrapmaa.service.SaldoService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:pagamento-snapshot-integration;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.abrir-navegador=false",
        "spring.main.headless=true"
})
@AutoConfigureMockMvc
@Transactional
class PagamentoSnapshotIntegrationTest {

    @Autowired
    private PagamentoService pagamentoService;

    @Autowired
    private EntregaAgricultorService entregaService;

    @Autowired
    private SaldoService saldoService;

    @Autowired
    private AgricultorRepository agricultorRepository;

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private FuncionarioRepository funcionarioRepository;

    @Autowired
    private EntregaAgricultorRepository entregaRepository;

    @Autowired
    private PagamentoRepository pagamentoRepository;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtService jwtService;

    @PersistenceContext
    private EntityManager entityManager;

    private Funcionario administrador;
    private Funcionario recebedor;
    private Agricultor agricultor;

    @BeforeEach
    void preparar() {
        pagamentoRepository.deleteAll();
        entregaRepository.deleteAll();
        agricultorRepository.deleteAll();
        produtoRepository.deleteAll();
        funcionarioRepository.deleteAll();

        administrador = funcionarioRepository.save(Funcionario.builder()
                .nome("Administrador Original").cargo("Administrador").login("admin.snapshot")
                .senha("hash").papel(Papel.ADMINISTRADOR).ativo(true).build());
        recebedor = funcionarioRepository.save(Funcionario.builder()
                .nome("Recebedor").cargo("Recebedor").login("recebedor.snapshot")
                .senha("hash").papel(Papel.FUNCIONARIO).ativo(true).build());
        agricultor = agricultorRepository.save(Agricultor.builder()
                .nome("Agricultora Original").cpf("11122233396").numeroDap("DAP-ORIGINAL")
                .validadeDap(LocalDate.of(2030, 12, 31)).ativo(true).build());
    }

    @Test
    @DisplayName("autorizacao persiste valores aprovados, com dados operacionais atuais no endpoint")
    void persisteSnapshotFinanceiroEEndpointConsultaSomenteItensPersistidos() throws Exception {
        Produto feijao = salvarProduto("Feijao|Especial", "2.50");
        Produto farinha = salvarProduto("Farinha", "4.20");
        registrarEntrega(LocalDate.of(2026, 5, 10),
                item(feijao, "1.250"), item(farinha, "2.000"));

        Pagamento autorizado = pagamentoService.autorizar(agricultor.getId(), 5, 2026, administrador.getLogin());
        assertThat(autorizado.getItens()).hasSize(2);
        assertThat(autorizado.getItens()).extracting("nomeProduto")
                .containsExactly("Feijao|Especial", "Farinha");
        assertThat(autorizado.getItens()).extracting("quantidadeKg")
                .containsExactly(new BigDecimal("1.250"), new BigDecimal("2.000"));
        assertThat(autorizado.getItens()).extracting("precoUnitario")
                .containsExactly(new BigDecimal("2.50"), new BigDecimal("4.20"));
        assertThat(autorizado.getItens()).extracting("subtotal")
                .containsExactly(new BigDecimal("3.13"), new BigDecimal("8.40"));
        assertThat(autorizado.getItens().stream().map(i -> i.getSubtotal())
                .reduce(BigDecimal.ZERO, BigDecimal::add)).isEqualByComparingTo(autorizado.getValorTotal());
        assertThat(autorizado.getItens().stream().map(i -> i.getQuantidadeKg())
                .reduce(BigDecimal.ZERO, BigDecimal::add)).isEqualByComparingTo(autorizado.getQuantidadeTotalKg());
        assertThat(autorizado.getValorTotal()).isEqualByComparingTo("11.53");
        assertThat(autorizado.getQuantidadeTotalKg()).isEqualByComparingTo("3.250");

        feijao.setNome("Feijao Renomeado");
        feijao.setPrecoKg(new BigDecimal("99.99"));
        farinha.setNome("Farinha Renomeada");
        farinha.setPrecoKg(new BigDecimal("88.88"));
        produtoRepository.saveAll(List.of(feijao, farinha));
        agricultor.setNome("Agricultora Atualizada");
        agricultor.setCpf("98765432100");
        agricultor.setNumeroDap("DAP-ATUALIZADA");
        agricultorRepository.save(agricultor);
        administrador.setNome("Administrador Atualizado");
        funcionarioRepository.save(administrador);
        entityManager.flush();
        entityManager.clear();

        List<Pagamento> listados = pagamentoRepository.findAllByOrderByDataPagamentoDescIdDesc();
        assertThat(listados).hasSize(1);
        var persistenceUnitUtil = entityManager.getEntityManagerFactory().getPersistenceUnitUtil();
        assertThat(persistenceUnitUtil.isLoaded(listados.get(0), "agricultor")).isTrue();
        assertThat(persistenceUnitUtil.isLoaded(listados.get(0), "autorizadoPor")).isTrue();
        assertThat(persistenceUnitUtil.isLoaded(listados.get(0), "itens")).isTrue();

        Pagamento persistido = pagamentoService.buscarPorId(autorizado.getId());
        assertThat(persistido.getAgricultor().getNome()).isEqualTo("Agricultora Atualizada");
        assertThat(persistido.getAgricultor().getCpf()).isEqualTo("98765432100");
        assertThat(persistido.getAgricultor().getNumeroDap()).isEqualTo("DAP-ATUALIZADA");
        assertThat(persistido.getAutorizadoPor().getNome()).isEqualTo("Administrador Atualizado");
        assertThat(persistido.getItens()).extracting("nomeProduto")
                .containsExactly("Feijao|Especial", "Farinha");
        assertThat(persistido.getItens()).extracting("precoUnitario")
                .containsExactly(new BigDecimal("2.50"), new BigDecimal("4.20"));

        entregaRepository.deleteAll();
        mockMvc.perform(get("/api/pagamentos/" + autorizado.getId())
                        .header("Authorization", bearerAdministrador()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.agricultor.nome").value("Agricultora Atualizada"))
                .andExpect(jsonPath("$.agricultor.cpf").value("98765432100"))
                .andExpect(jsonPath("$.agricultor.numeroDap").value("DAP-ATUALIZADA"))
                .andExpect(jsonPath("$.autorizadoPor.nome").value("Administrador Atualizado"))
                .andExpect(jsonPath("$.itens.length()").value(2))
                .andExpect(jsonPath("$.itens[0].produto").value("Feijao|Especial"))
                .andExpect(jsonPath("$.itens[0].precoUnitario").value(2.50))
                .andExpect(jsonPath("$.valorTotal").value(11.53))
                .andExpect(jsonPath("$.quantidadeTotalKg").value(3.250));
    }

    @Test
    @DisplayName("saldo e pagamentos exigem administrador e mantem endpoints funcionais")
    void saldoEPagamentosSaoExclusivosDeAdministrador() throws Exception {
        Produto produto = salvarProduto("Milho", "2.00");
        registrarEntrega(LocalDate.of(2026, 5, 10), item(produto, "1.000"));

        String saldoPeriodo = "/api/saldos?mes=5&ano=2026";
        String saldoAgricultor = "/api/saldos/agricultor/" + agricultor.getId() + "?mes=5&ano=2026";
        for (String endpoint : List.of(saldoPeriodo, saldoAgricultor)) {
            mockMvc.perform(get(endpoint)).andExpect(status().isUnauthorized());
            mockMvc.perform(get(endpoint).header("Authorization", bearerFuncionario()))
                    .andExpect(status().isForbidden());
        }
        mockMvc.perform(get(saldoPeriodo).header("Authorization", bearerAdministrador()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].totalEntregas").value(1));
        mockMvc.perform(get(saldoAgricultor).header("Authorization", bearerAdministrador()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalEntregas").value(1));

        String corpoAutorizacao = "{\"agricultorId\":" + agricultor.getId()
                + ",\"mes\":5,\"ano\":2026}";
        mockMvc.perform(get("/api/pagamentos"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/pagamentos").header("Authorization", bearerFuncionario()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/pagamentos/1"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/pagamentos/1").header("Authorization", bearerFuncionario()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/pagamentos/autorizar")
                        .contentType(MediaType.APPLICATION_JSON).content(corpoAutorizacao))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/pagamentos/autorizar")
                        .header("Authorization", bearerFuncionario())
                        .contentType(MediaType.APPLICATION_JSON).content(corpoAutorizacao))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/pagamentos/1"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/pagamentos/1")
                        .header("Authorization", bearerFuncionario()))
                .andExpect(status().isForbidden());

        String resposta = mockMvc.perform(post("/api/pagamentos/autorizar")
                        .header("Authorization", bearerAdministrador())
                        .contentType(MediaType.APPLICATION_JSON).content(corpoAutorizacao))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.valorTotal").value(2.00))
                .andReturn().getResponse().getContentAsString();
        long pagamentoId = objectMapper.readTree(resposta).get("id").asLong();

        mockMvc.perform(get("/api/pagamentos")
                        .header("Authorization", bearerAdministrador()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(pagamentoId));
        mockMvc.perform(get("/api/pagamentos/" + pagamentoId)
                        .header("Authorization", bearerAdministrador()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(pagamentoId));
        mockMvc.perform(delete("/api/pagamentos/" + pagamentoId)
                        .header("Authorization", bearerAdministrador()))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("cancelamento remove pagamento e itens e permite autorizacao atualizada")
    void cancelamentoRemoveItensEReabrePeriodoParaNovoSnapshot() {
        Produto produto = salvarProduto("Milho", "2.00");
        registrarEntrega(LocalDate.of(2026, 5, 10), item(produto, "1.000"));
        Pagamento primeira = pagamentoService.autorizar(
                agricultor.getId(), 5, 2026, administrador.getLogin());
        assertThat(primeira.getItens()).hasSize(1);
        assertThat(entityManager.createQuery("select count(item) from ItemPagamento item", Long.class)
                .getSingleResult()).isEqualTo(1L);

        pagamentoService.cancelar(primeira.getId());
        assertThat(pagamentoRepository.findById(primeira.getId())).isEmpty();
        assertThat(pagamentoRepository.count()).isZero();
        assertThat(entityManager.createQuery("select count(item) from ItemPagamento item", Long.class)
                .getSingleResult()).isZero();

        entregaService.excluir(entregaRepository.findAll().get(0).getId());
        produto.setNome("Milho Atualizado");
        produto.setPrecoKg(new BigDecimal("3.00"));
        produtoRepository.save(produto);
        registrarEntrega(LocalDate.of(2026, 5, 11), item(produto, "2.000"));

        Pagamento segunda = pagamentoService.autorizar(
                agricultor.getId(), 5, 2026, administrador.getLogin());
        assertThat(segunda.getId()).isNotEqualTo(primeira.getId());
        assertThat(segunda.getItens()).hasSize(1);
        assertThat(segunda.getItens().get(0).getNomeProduto()).isEqualTo("Milho Atualizado");
        assertThat(segunda.getItens().get(0).getPrecoUnitario()).isEqualByComparingTo("3.00");
        assertThat(segunda.getItens().get(0).getSubtotal()).isEqualByComparingTo("6.00");
    }

    @Test
    @DisplayName("agrupamento usa id do produto e preco e preserva nomes com separador")
    void agrupamentoSeparaProdutosEPrecosSemColisaoTextual() {
        Produto primeiro = salvarProduto("Abobora|Especial", "2.00");
        Produto segundo = salvarProduto("Abobora|Especial B", "2.00");
        registrarEntrega(LocalDate.of(2026, 5, 1), item(primeiro, "1.000"), item(segundo, "1.000"));

        primeiro.setPrecoKg(new BigDecimal("3.00"));
        produtoRepository.save(primeiro);
        registrarEntrega(LocalDate.of(2026, 5, 2), item(primeiro, "2.000"));

        var saldo = saldoService.calcular(agricultor.getId(), 5, 2026);
        assertThat(saldo.itens()).hasSize(3);
        assertThat(saldo.itens()).extracting("produtoId")
                .containsExactly(primeiro.getId(), segundo.getId(), primeiro.getId());
        assertThat(saldo.itens()).extracting("precoUnitario")
                .containsExactly(new BigDecimal("2.00"), new BigDecimal("2.00"), new BigDecimal("3.00"));
        assertThat(saldo.itens()).extracting("quantidadeKg")
                .containsExactly(new BigDecimal("1.000"), new BigDecimal("1.000"), new BigDecimal("2.000"));
    }

    private Produto salvarProduto(String nome, String preco) {
        return produtoRepository.save(Produto.builder()
                .nome(nome).precoKg(new BigDecimal(preco)).ativo(true).build());
    }

    private EntregaAgricultorCriacaoDTO.ItemCriacao item(Produto produto, String quantidade) {
        return new EntregaAgricultorCriacaoDTO.ItemCriacao(
                new ProdutoReferenciaDTO(produto.getId()),
                new BigDecimal(quantidade));
    }

    private void registrarEntrega(LocalDate data, EntregaAgricultorCriacaoDTO.ItemCriacao... itens) {
        entregaService.registrar(new EntregaAgricultorCriacaoDTO(
                new EntregaAgricultorCriacaoDTO.AgricultorReferencia(agricultor.getId()),
                data,
                new ArrayList<>(List.of(itens))), recebedor.getLogin());
    }

    private String bearerAdministrador() {
        return "Bearer " + jwtService.gerarToken(
                administrador.getLogin(), administrador.getPapel().name(),
                administrador.getId(), administrador.getVersaoSessao());
    }

    private String bearerFuncionario() {
        return "Bearer " + jwtService.gerarToken(
                recebedor.getLogin(), recebedor.getPapel().name(),
                recebedor.getId(), recebedor.getVersaoSessao());
    }
}
