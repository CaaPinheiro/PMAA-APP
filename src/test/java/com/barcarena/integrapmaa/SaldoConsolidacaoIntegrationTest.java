package com.barcarena.integrapmaa;

import com.barcarena.integrapmaa.dto.EntregaAgricultorCriacaoDTO;
import com.barcarena.integrapmaa.dto.ProdutoReferenciaDTO;
import com.barcarena.integrapmaa.dto.SaldoMensal;
import com.barcarena.integrapmaa.model.Agricultor;
import com.barcarena.integrapmaa.model.Funcionario;
import com.barcarena.integrapmaa.model.Produto;
import com.barcarena.integrapmaa.model.enums.Papel;
import com.barcarena.integrapmaa.repository.AgricultorRepository;
import com.barcarena.integrapmaa.repository.EntregaAgricultorRepository;
import com.barcarena.integrapmaa.repository.FuncionarioRepository;
import com.barcarena.integrapmaa.repository.PagamentoRepository;
import com.barcarena.integrapmaa.repository.ProdutoRepository;
import com.barcarena.integrapmaa.service.EntregaAgricultorService;
import com.barcarena.integrapmaa.service.PagamentoService;
import com.barcarena.integrapmaa.service.SaldoService;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Valida a consolidação de saldos do período (RF05): número de consultas
 * estável independente da quantidade de agricultores e preservação dos
 * cálculos financeiros.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:saldo-consolidacao;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.generate_statistics=true",
        "app.abrir-navegador=false",
        "spring.main.headless=true"
})
class SaldoConsolidacaoIntegrationTest {

    private static final int MES = 5;
    private static final int ANO = 2026;

    @Autowired
    private SaldoService saldoService;

    @Autowired
    private EntregaAgricultorService entregaService;

    @Autowired
    private PagamentoService pagamentoService;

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
    private EntityManagerFactory entityManagerFactory;

    private Funcionario recebedor;
    private Funcionario administrador;

    @BeforeEach
    void preparar() {
        pagamentoRepository.deleteAll();
        entregaRepository.deleteAll();
        agricultorRepository.deleteAll();
        produtoRepository.deleteAll();
        funcionarioRepository.deleteAll();

        administrador = funcionarioRepository.save(Funcionario.builder()
                .nome("Administrador Saldo").cargo("Administrador").login("admin.saldo")
                .senha("hash").papel(Papel.ADMINISTRADOR).ativo(true).build());
        recebedor = funcionarioRepository.save(Funcionario.builder()
                .nome("Recebedor Saldo").cargo("Recebedor").login("recebedor.saldo")
                .senha("hash").papel(Papel.FUNCIONARIO).ativo(true).build());
    }

    @Test
    @DisplayName("numero de consultas da consolidacao nao cresce com o numero de agricultores")
    void consolidacaoNaoMultiplicaConsultasPorAgricultor() {
        Produto arroz = salvarProduto("Arroz", "5.00");

        Agricultor primeiro = salvarAgricultor("Ana", "11122233396", "DAP-ANA");
        registrarEntrega(primeiro, arroz, LocalDate.of(ANO, MES, 2), "10.000");
        long consultasComUm = contarConsultas(() -> saldoService.calcularTodos(MES, ANO));

        for (int indice = 1; indice <= 4; indice++) {
            Agricultor agricultor = salvarAgricultor(
                    "Agricultor " + indice,
                    String.format("123456789%02d", 10 + indice),
                    "DAP-" + indice);
            registrarEntrega(agricultor, arroz, LocalDate.of(ANO, MES, 3), "2.000");
        }

        long consultasComCinco = contarConsultas(() -> saldoService.calcularTodos(MES, ANO));

        assertThat(consultasComCinco)
                .as("consultas com 1 e 5 agricultores devem ser iguais")
                .isEqualTo(consultasComUm);
        assertThat(consultasComCinco).isLessThanOrEqualTo(3);
    }

    @Test
    @DisplayName("consolidacao preserva totais, snapshots de preco, ordenacao e flags de pagamento")
    void consolidacaoPreservaValoresFinanceirosEOrdenacao() {
        Produto arroz = salvarProduto("Arroz", "5.00");
        Produto banana = salvarProduto("Banana", "3.00");

        Agricultor bruno = salvarAgricultor("Bruno", "12345678901", "DAP-BRUNO");
        Agricultor ana = salvarAgricultor("Ana", "11122233396", "DAP-ANA");

        registrarEntrega(ana, arroz, LocalDate.of(ANO, MES, 1), "2.000");
        registrarEntrega(ana, banana, LocalDate.of(ANO, MES, 2), "1.500");

        Produto arrozReajustado = produtoRepository.findById(arroz.getId()).orElseThrow();
        arrozReajustado.setPrecoKg(new BigDecimal("6.00"));
        produtoRepository.save(arrozReajustado);
        registrarEntrega(ana, arroz, LocalDate.of(ANO, MES, 3), "1.000");

        registrarEntrega(bruno, banana, LocalDate.of(ANO, MES, 4), "2.000");

        pagamentoService.autorizar(ana.getId(), MES, ANO, administrador.getLogin());

        List<SaldoMensal> saldos = saldoService.calcularTodos(MES, ANO);

        assertThat(saldos).extracting(SaldoMensal::agricultorNome)
                .containsExactly("Ana", "Bruno");

        SaldoMensal saldoAna = saldos.get(0);
        assertThat(saldoAna.totalEntregas()).isEqualTo(3);
        assertThat(saldoAna.itens()).hasSize(3);
        assertThat(saldoAna.itens().get(0).produto()).isEqualTo("Arroz");
        assertThat(saldoAna.itens().get(0).precoUnitario()).isEqualByComparingTo("5.00");
        assertThat(saldoAna.itens().get(0).quantidadeKg()).isEqualByComparingTo("2.000");
        assertThat(saldoAna.itens().get(0).subtotal()).isEqualByComparingTo("10.00");
        assertThat(saldoAna.itens().get(1).produto()).isEqualTo("Banana");
        assertThat(saldoAna.itens().get(1).subtotal()).isEqualByComparingTo("4.50");
        assertThat(saldoAna.itens().get(2).produto()).isEqualTo("Arroz");
        assertThat(saldoAna.itens().get(2).precoUnitario()).isEqualByComparingTo("6.00");
        assertThat(saldoAna.itens().get(2).subtotal()).isEqualByComparingTo("6.00");
        assertThat(saldoAna.quantidadeTotalKg()).isEqualByComparingTo("4.500");
        assertThat(saldoAna.valorTotal()).isEqualByComparingTo("20.50");
        assertThat(saldoAna.pago()).isTrue();
        assertThat(saldoAna.dataPagamento()).isNotNull();

        SaldoMensal saldoBruno = saldos.get(1);
        assertThat(saldoBruno.totalEntregas()).isEqualTo(1);
        assertThat(saldoBruno.itens()).hasSize(1);
        assertThat(saldoBruno.quantidadeTotalKg()).isEqualByComparingTo("2.000");
        assertThat(saldoBruno.valorTotal()).isEqualByComparingTo("6.00");
        assertThat(saldoBruno.pago()).isFalse();
        assertThat(saldoBruno.dataPagamento()).isNull();
    }

    private long contarConsultas(Supplier<?> acao) {
        Statistics estatisticas = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        estatisticas.clear();
        acao.get();
        return estatisticas.getPrepareStatementCount();
    }

    private Produto salvarProduto(String nome, String preco) {
        return produtoRepository.save(Produto.builder()
                .nome(nome).precoKg(new BigDecimal(preco)).ativo(true).build());
    }

    private Agricultor salvarAgricultor(String nome, String cpf, String dap) {
        return agricultorRepository.save(Agricultor.builder()
                .nome(nome).cpf(cpf).numeroDap(dap)
                .validadeDap(LocalDate.of(2030, 12, 31)).ativo(true).build());
    }

    private void registrarEntrega(Agricultor agricultor, Produto produto,
                                  LocalDate data, String quantidadeKg) {
        entregaService.registrar(new EntregaAgricultorCriacaoDTO(
                new EntregaAgricultorCriacaoDTO.AgricultorReferencia(agricultor.getId()),
                data,
                List.of(new EntregaAgricultorCriacaoDTO.ItemCriacao(
                        new ProdutoReferenciaDTO(produto.getId()),
                        new BigDecimal(quantidadeKg)))), recebedor.getLogin());
    }
}
