package com.barcarena.integrapmaa;

import com.barcarena.integrapmaa.exception.RecursoNaoEncontradoException;
import com.barcarena.integrapmaa.exception.RegraNegocioException;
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
import com.barcarena.integrapmaa.service.EntregaAgricultorService;
import com.barcarena.integrapmaa.service.PagamentoService;
import com.barcarena.integrapmaa.service.SaldoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.security.Principal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Caracteriza as regras de {@link EntregaAgricultorService} chamado diretamente,
 * sem passar pelo controller. Demonstra que a validacao e o bloqueio de periodo
 * pago vivem no servico, independentemente da origem da chamada.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:entrega-agricultor-servico-caracterizacao;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.abrir-navegador=false",
        "spring.main.headless=true"
})
class EntregaAgricultorServiceCaracterizacaoTest {

    @Autowired
    private EntregaAgricultorService service;

    @Autowired
    private SaldoService saldoService;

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

    private Funcionario atendente;
    private Funcionario administrador;
    private Funcionario recebedor;
    private Agricultor agricultor;
    private Produto produto;
    private Produto banana;

    @BeforeEach
    void prepararCenario() {
        pagamentoRepository.deleteAll();
        entregaRepository.deleteAll();
        agricultorRepository.deleteAll();
        produtoRepository.deleteAll();
        funcionarioRepository.deleteAll();

        atendente = funcionarioRepository.save(Funcionario.builder()
                .nome("Atendente Servico").cargo("Atendente").login("atendente.servico")
                .senha("hash-irrelevante").papel(Papel.FUNCIONARIO).ativo(true).build());
        administrador = funcionarioRepository.save(Funcionario.builder()
                .nome("Administrador Servico").cargo("Administrador").login("admin.servico")
                .senha("hash-irrelevante").papel(Papel.ADMINISTRADOR).ativo(true).build());
        recebedor = funcionarioRepository.save(Funcionario.builder()
                .nome("Recebedor Servico").cargo("Recebedor").login("recebedor.servico")
                .senha("hash-irrelevante").papel(Papel.FUNCIONARIO).ativo(true).build());
        agricultor = agricultorRepository.save(Agricultor.builder()
                .nome("Maria Servico").cpf("11122233396").numeroDap("DAP-SERVICO")
                .validadeDap(LocalDate.of(2030, 12, 31)).ativo(true).build());
        produto = produtoRepository.save(Produto.builder()
                .nome("Macaxeira").precoKg(BigDecimal.valueOf(4.5)).ativo(true).build());
        banana = produtoRepository.save(Produto.builder()
                .nome("Banana").precoKg(new BigDecimal("3.00")).ativo(true).build());
    }

    private ItemEntregaAgricultor item(Produto produto, double quantidadeKg) {
        return item(produto, BigDecimal.valueOf(quantidadeKg));
    }

    private ItemEntregaAgricultor item(Produto produto, BigDecimal quantidadeKg) {
        ItemEntregaAgricultor item = new ItemEntregaAgricultor();
        item.setProduto(produto);
        item.setQuantidadeKg(quantidadeKg);
        return item;
    }

    private EntregaAgricultor dados(Agricultor agricultor, LocalDate data, ItemEntregaAgricultor... itens) {
        EntregaAgricultor entrega = new EntregaAgricultor();
        entrega.setAgricultor(agricultor);
        entrega.setDataEntrega(data);
        entrega.setItens(new ArrayList<>(List.of(itens)));
        entrega.setRegistradoPor(recebedor);
        return entrega;
    }

    private EntregaAgricultor dadosSemResponsavel(Agricultor agricultor, LocalDate data,
                                                  ItemEntregaAgricultor... itens) {
        EntregaAgricultor entrega = dados(agricultor, data, itens);
        entrega.setRegistradoPor(null);
        return entrega;
    }

    private Pagamento pagamento(int mes, int ano) {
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

    // ---------------------------------------------------------------- cadastro

    @Test
    @DisplayName("servico registra recebimento valido e persiste o funcionario selecionado")
    void servicoRegistraRecebimentoValido() {
        EntregaAgricultor salva = service.registrar(
                dados(agricultor, LocalDate.of(2026, 5, 10), item(produto, 10.0)), "recebedor.servico");

        assertThat(salva.getId()).isNotNull();
        assertThat(salva.getRegistradoPor().getId()).isEqualTo(recebedor.getId());
        assertThat(salva.getRegistradoPor().getId()).isNotEqualTo(atendente.getId());
        assertThat(salva.getItens()).hasSize(1);
        assertThat(salva.getItens().get(0).getPrecoPraticado()).isEqualByComparingTo("4.50");
        assertThat(salva.calcularTotalKg()).isEqualByComparingTo("10.000");
        assertThat(salva.calcularValorTotal()).isEqualByComparingTo("45.00");
    }

    @Test
    @DisplayName("servico exige agricultor, data e ao menos um item")
    void servicoValidaCamposObrigatorios() {
        assertThatThrownBy(() -> service.registrar(dados(null, LocalDate.of(2026, 5, 10), item(produto, 1.0)), "Login"))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Informe o agricultor da entrega");

        assertThatThrownBy(() -> service.registrar(dados(agricultor, null, item(produto, 1.0)), "Login"))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Informe a data da entrega");

        assertThatThrownBy(() -> service.registrar(dados(agricultor, LocalDate.of(2026, 5, 10)), "Login"))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("A entrega deve conter pelo menos um item");
    }

    @Test
    @DisplayName("servico exige produto e quantidade positiva em cada item")
    void servicoValidaItens() {
        assertThatThrownBy(() -> service.registrar(
                dados(agricultor, LocalDate.of(2026, 5, 10), item(null, 1.0)), "Login"))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Selecione o produto de cada item");

        assertThatThrownBy(() -> service.registrar(
                dados(agricultor, LocalDate.of(2026, 5, 10), item(produto, 0.0)), "Login"))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("A quantidade de cada item deve ser maior que zero");
    }

    @Test
    @DisplayName("servico lanca nao encontrado para agricultor e produto inexistentes")
    void servicoLancaNaoEncontrado() {
        Agricultor inexistente = Agricultor.builder().id(999999L).build();

        assertThatThrownBy(() -> service.registrar(
                dados(inexistente, LocalDate.of(2026, 5, 10), item(produto, 1.0)), "Login"))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessageContaining("Agricultor nao encontrado");

        Produto produtoInexistente = Produto.builder().id(999999L).build();

        assertThatThrownBy(() -> service.registrar(
                dados(agricultor, LocalDate.of(2026, 5, 10), item(produtoInexistente, 1.0)), "Login"))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessageContaining("Produto nao encontrado");
    }

    @Test
    @DisplayName("saldo agrupa produto e preco praticado e mantem escala decimal no pagamento")
    void saldoEAutorizacaoMantemPrecisaoDecimal() {
        produto.setPrecoKg(new BigDecimal("1.01"));
        produtoRepository.save(produto);
        service.registrar(dados(agricultor, LocalDate.of(2026, 5, 1),
                item(produto, new BigDecimal("1.005"))), "recebedor.servico");
        service.registrar(dados(agricultor, LocalDate.of(2026, 5, 2),
                item(produto, new BigDecimal("1.005"))), "recebedor.servico");

        produto.setPrecoKg(new BigDecimal("2.01"));
        produtoRepository.save(produto);
        service.registrar(dados(agricultor, LocalDate.of(2026, 5, 3),
                item(produto, new BigDecimal("0.500"))), "recebedor.servico");
        service.registrar(dados(agricultor, LocalDate.of(2026, 5, 4),
                item(banana, new BigDecimal("0.333"))), "recebedor.servico");

        var saldo = saldoService.calcular(agricultor.getId(), 5, 2026);
        assertThat(saldo.itens()).hasSize(3);
        assertThat(saldo.itens().get(0).quantidadeKg()).isEqualByComparingTo("2.010");
        assertThat(saldo.itens().get(0).precoUnitario()).isEqualByComparingTo("1.01");
        assertThat(saldo.itens().get(0).subtotal()).isEqualByComparingTo("2.04");
        assertThat(saldo.itens().get(1).quantidadeKg()).isEqualByComparingTo("0.500");
        assertThat(saldo.itens().get(1).precoUnitario()).isEqualByComparingTo("2.01");
        assertThat(saldo.itens().get(1).subtotal()).isEqualByComparingTo("1.01");
        assertThat(saldo.itens().get(2).subtotal()).isEqualByComparingTo("1.00");
        assertThat(saldo.quantidadeTotalKg()).isEqualByComparingTo("2.843");
        assertThat(saldo.valorTotal()).isEqualByComparingTo("4.05");

        Pagamento pagamento = pagamentoService.autorizar(agricultor.getId(), 5, 2026, "admin.servico");
        assertThat(pagamento.getValorTotal()).isEqualByComparingTo("4.05");
        assertThat(pagamento.getQuantidadeTotalKg()).isEqualByComparingTo("2.843");
        Pagamento persistido = pagamentoRepository.findById(pagamento.getId()).orElseThrow();
        assertThat(persistido.getValorTotal()).isEqualByComparingTo("4.05");
        assertThat(persistido.getQuantidadeTotalKg()).isEqualByComparingTo("2.843");
        assertThat(persistido.getValorTotal().scale()).isEqualTo(2);
        assertThat(persistido.getQuantidadeTotalKg().scale()).isEqualTo(3);
        assertThat(entregaRepository.buscarPorAgricultorNoPeriodo(agricultor.getId(), 5, 2026).stream()
                .map(EntregaAgricultor::calcularValorTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)).isEqualByComparingTo(saldo.valorTotal());

        pagamentoService.cancelar(pagamento.getId());
        assertThat(pagamentoRepository.findById(pagamento.getId())).isEmpty();
        service.registrar(dados(agricultor, LocalDate.of(2026, 5, 5),
                item(produto, new BigDecimal("0.100"))), "recebedor.servico");
    }

    // ------------------------------------------------------------- periodo pago

    @Test
    @DisplayName("servico bloqueia inclusao em mes/ano pago")
    void servicoBloqueiaInclusaoEmPeriodoPago() {
        pagamento(5, 2026);

        assertThatThrownBy(() -> service.registrar(
                dados(agricultor, LocalDate.of(2026, 5, 10), item(produto, 1.0)), "Login"))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("O pagamento de 5/2026 deste agricultor ja foi autorizado. "
                          + "As entregas do periodo nao podem mais ser alteradas.");

        assertThat(entregaRepository.count()).isZero();
    }

    @Test
    @DisplayName("servico bloqueia exclusao em mes/ano pago")
    void servicoBloqueiaExclusaoEmPeriodoPago() {
        EntregaAgricultor salva = service.registrar(
                dados(agricultor, LocalDate.of(2026, 5, 10), item(produto, 1.0)), "Login");
        pagamento(5, 2026);

        assertThatThrownBy(() -> service.excluir(salva.getId()))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("O pagamento de 5/2026 deste agricultor ja foi autorizado");

        assertThat(entregaRepository.findById(salva.getId())).isPresent();
    }

    @Test
    @DisplayName("servico permite inclusao e exclusao em periodo nao pago")
    void servicoPermiteOperacoesEmPeriodoNaoPago() {
        pagamento(6, 2026);

        EntregaAgricultor salva = service.registrar(
                dados(agricultor, LocalDate.of(2026, 5, 10), item(produto, 1.0)), "Login");
        assertThat(salva.getId()).isNotNull();

        service.excluir(salva.getId());
        assertThat(entregaRepository.findById(salva.getId())).isEmpty();
    }

    @Test
    @DisplayName("bloqueio considera mes e ano: mesmo mes de outro ano nao e bloqueado")
    void bloqueioConsideraMesEAno() {
        pagamento(5, 2026);

        EntregaAgricultor salva = service.registrar(
                dados(agricultor, LocalDate.of(2025, 5, 10), item(produto, 1.0)), "Login");
        assertThat(salva.getId()).isNotNull();

        // O mesmo mes em outro ano tambem pode ser excluido.
        service.excluir(salva.getId());
    }

    @Test
    @DisplayName("exclusao de id inexistente lanca nao encontrado")
    void exclusaoDeIdInexistenteLancaNaoEncontrado() {
        assertThatThrownBy(() -> service.excluir(999999L))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessageContaining("Entrega nao encontrada");
    }
}
