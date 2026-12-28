package com.barcarena.integrapmaa;

import com.barcarena.integrapmaa.dto.EntregaAgricultorCriacaoDTO;
import com.barcarena.integrapmaa.dto.ProdutoReferenciaDTO;
import com.barcarena.integrapmaa.exception.GlobalExceptionHandler;
import com.barcarena.integrapmaa.exception.RegraNegocioException;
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
import com.barcarena.integrapmaa.service.EntregaAgricultorService;
import com.barcarena.integrapmaa.service.PagamentoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Simula duas tentativas concorrentes de autorizar o mesmo pagamento,
 * garantindo que a restrição de unicidade continua impedindo duplicidades e
 * que os snapshots permanecem consistentes.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:pagamento-concorrencia;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.abrir-navegador=false",
        "spring.main.headless=true"
})
class PagamentoAutorizacaoConcorrenciaIntegrationTest {

    private static final int MES = 5;
    private static final int ANO = 2026;

    @Autowired
    private PagamentoService pagamentoService;

    @Autowired
    private EntregaAgricultorService entregaService;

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

    private Funcionario administrador;
    private Funcionario recebedor;
    private Agricultor agricultor;
    private Produto produto;

    @BeforeEach
    void preparar() {
        pagamentoRepository.deleteAll();
        entregaRepository.deleteAll();
        agricultorRepository.deleteAll();
        produtoRepository.deleteAll();
        funcionarioRepository.deleteAll();

        administrador = funcionarioRepository.save(Funcionario.builder()
                .nome("Administrador Concorrencia").cargo("Administrador").login("admin.concorrencia")
                .senha("hash").papel(Papel.ADMINISTRADOR).ativo(true).build());
        recebedor = funcionarioRepository.save(Funcionario.builder()
                .nome("Recebedor Concorrencia").cargo("Recebedor").login("recebedor.concorrencia")
                .senha("hash").papel(Papel.FUNCIONARIO).ativo(true).build());
        agricultor = agricultorRepository.save(Agricultor.builder()
                .nome("Agricultor Concorrencia").cpf("11122233396").numeroDap("DAP-CONCORRENCIA")
                .validadeDap(LocalDate.of(2030, 12, 31)).ativo(true).build());
        produto = produtoRepository.save(Produto.builder()
                .nome("Macaxeira").precoKg(new BigDecimal("4.50")).ativo(true).build());

        entregaService.registrar(new EntregaAgricultorCriacaoDTO(
                new EntregaAgricultorCriacaoDTO.AgricultorReferencia(agricultor.getId()),
                LocalDate.of(ANO, MES, 10),
                List.of(new EntregaAgricultorCriacaoDTO.ItemCriacao(
                        new ProdutoReferenciaDTO(produto.getId()), new BigDecimal("10.000")))),
                recebedor.getLogin());
    }

    @Test
    @DisplayName("duas autorizacoes concorrentes persistem apenas uma")
    void autorizacoesConcorrentesNaoDuplicamPagamento() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch prontos = new CountDownLatch(2);
        CountDownLatch largada = new CountDownLatch(1);

        try {
            Future<Object> primeira = executor.submit(
                    () -> autorizarNaLargada(prontos, largada));
            Future<Object> segunda = executor.submit(
                    () -> autorizarNaLargada(prontos, largada));

            assertThat(prontos.await(10, TimeUnit.SECONDS)).isTrue();
            largada.countDown();

            List<Object> resultados = List.of(
                    primeira.get(20, TimeUnit.SECONDS),
                    segunda.get(20, TimeUnit.SECONDS));

            List<Pagamento> sucessos = resultados.stream()
                    .filter(Pagamento.class::isInstance)
                    .map(Pagamento.class::cast)
                    .toList();
            List<Throwable> falhas = resultados.stream()
                    .filter(Throwable.class::isInstance)
                    .map(Throwable.class::cast)
                    .toList();

            assertThat(sucessos).hasSize(1);
            assertThat(falhas).hasSize(1);
            assertThat(falhas.get(0)).isInstanceOfAny(
                    RegraNegocioException.class, DataIntegrityViolationException.class);

            Pagamento autorizado = pagamentoRepository
                    .findByAgricultorIdAndMesReferenciaAndAnoReferencia(agricultor.getId(), MES, ANO)
                    .orElseThrow();
            Pagamento persistido = pagamentoRepository.findWithItensById(autorizado.getId())
                    .orElseThrow();
            assertThat(pagamentoRepository.count()).isEqualTo(1);
            assertThat(persistido.getItens()).hasSize(1);
            assertThat(persistido.getItens().get(0).getNomeProduto()).isEqualTo("Macaxeira");
            assertThat(persistido.getItens().get(0).getQuantidadeKg()).isEqualByComparingTo("10.000");
            assertThat(persistido.getItens().get(0).getPrecoUnitario()).isEqualByComparingTo("4.50");
            assertThat(persistido.getItens().get(0).getSubtotal()).isEqualByComparingTo("45.00");
            assertThat(persistido.getValorTotal()).isEqualByComparingTo("45.00");
            assertThat(persistido.getQuantidadeTotalKg()).isEqualByComparingTo("10.000");
            assertThat(persistido.getAutorizadoPor().getId()).isEqualTo(administrador.getId());
            assertThat(entregaRepository.count()).isEqualTo(1);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    @DisplayName("violacao da unicidade permanece mapeada para HTTP 409")
    void conflitoDeIntegridadeRetornaHttp409() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        ResponseEntity<Map<String, Object>> resposta =
                handler.integridade(new DataIntegrityViolationException("pagamento duplicado"));

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(resposta.getBody()).containsEntry("status", 409);
    }

    private Object autorizarNaLargada(CountDownLatch prontos, CountDownLatch largada) {
        prontos.countDown();
        try {
            if (!largada.await(10, TimeUnit.SECONDS)) {
                return new IllegalStateException("Tempo esgotado na barreira de largada");
            }
            return pagamentoService.autorizar(
                    agricultor.getId(), MES, ANO, administrador.getLogin());
        } catch (Throwable falha) {
            return falha;
        }
    }
}
