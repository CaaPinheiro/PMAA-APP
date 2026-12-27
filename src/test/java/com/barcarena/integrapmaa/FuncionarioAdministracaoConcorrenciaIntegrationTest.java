package com.barcarena.integrapmaa;

import com.barcarena.integrapmaa.exception.RegraNegocioException;
import com.barcarena.integrapmaa.model.Funcionario;
import com.barcarena.integrapmaa.model.enums.Papel;
import com.barcarena.integrapmaa.repository.FuncionarioRepository;
import com.barcarena.integrapmaa.security.JwtService;
import com.barcarena.integrapmaa.service.FuncionarioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:funcionario-admin-lock-test;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.abrir-navegador=false",
        "spring.main.headless=true"
})
@AutoConfigureMockMvc
class FuncionarioAdministracaoConcorrenciaIntegrationTest {

    private static final String SENHA = "senha123";

    @Autowired
    private FuncionarioRepository funcionarioRepository;

    @Autowired
    private FuncionarioService funcionarioService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private final AtomicInteger loginSequencia = new AtomicInteger();

    @BeforeEach
    void limparFuncionarios() {
        funcionarioRepository.deleteAll();
        loginSequencia.set(0);
    }

    @Test
    void doisAdministradoresNaoConseguemDesativarSeSimultaneamente() throws Exception {
        Funcionario primeiro = criarFuncionario(Papel.ADMINISTRADOR, true);
        Funcionario segundo = criarFuncionario(Papel.ADMINISTRADOR, true);
        Funcionario solicitante = criarFuncionario(Papel.FUNCIONARIO, true);

        List<RuntimeException> falhas = executarSimultaneamente(
                () -> funcionarioService.alternarAtivo(primeiro.getId(), solicitante.getId()),
                () -> funcionarioService.alternarAtivo(segundo.getId(), solicitante.getId()));

        assertUmaOperacaoBloqueada(falhas);
        assertThat(funcionarioRepository.countByPapelAndAtivoTrue(Papel.ADMINISTRADOR)).isEqualTo(1);
    }

    @Test
    void doisAdministradoresNaoConseguemRebaixarSeSimultaneamente() throws Exception {
        Funcionario primeiro = criarFuncionario(Papel.ADMINISTRADOR, true);
        Funcionario segundo = criarFuncionario(Papel.ADMINISTRADOR, true);
        Funcionario solicitante = criarFuncionario(Papel.FUNCIONARIO, true);

        List<RuntimeException> falhas = executarSimultaneamente(
                () -> rebaixar(primeiro, solicitante),
                () -> rebaixar(segundo, solicitante));

        assertUmaOperacaoBloqueada(falhas);
        assertThat(funcionarioRepository.countByPapelAndAtivoTrue(Papel.ADMINISTRADOR)).isEqualTo(1);
    }

    @Test
    void desativacaoERebaixamentoConcorrentesDoMesmoAdministradorPermanecemConsistentes()
            throws Exception {
        Funcionario primeiro = criarFuncionario(Papel.ADMINISTRADOR, true);
        Funcionario alvo = criarFuncionario(Papel.ADMINISTRADOR, true);
        Funcionario terceiro = criarFuncionario(Papel.ADMINISTRADOR, true);
        long versaoInicial = alvo.getVersaoSessao();

        List<RuntimeException> falhas = executarSimultaneamente(
                () -> funcionarioService.alternarAtivo(alvo.getId(), primeiro.getId()),
                () -> rebaixar(alvo, terceiro));

        assertThat(falhas).isEmpty();
        Funcionario persistido = funcionarioRepository.findById(alvo.getId()).orElseThrow();
        assertThat(persistido.isAtivo()).isFalse();
        assertThat(persistido.getPapel()).isEqualTo(Papel.FUNCIONARIO);
        assertThat(persistido.getVersaoSessao()).isEqualTo(versaoInicial + 2);
        assertThat(funcionarioRepository.countByPapelAndAtivoTrue(Papel.ADMINISTRADOR)).isEqualTo(2);
    }

    @Test
    void duasReducoesConcorrentesComTresAdministradoresPreservamUmAtivo()
            throws Exception {
        Funcionario primeiro = criarFuncionario(Papel.ADMINISTRADOR, true);
        Funcionario segundo = criarFuncionario(Papel.ADMINISTRADOR, true);
        Funcionario terceiro = criarFuncionario(Papel.ADMINISTRADOR, true);
        Funcionario solicitante = criarFuncionario(Papel.FUNCIONARIO, true);

        List<RuntimeException> falhas = executarSimultaneamente(
                () -> funcionarioService.alternarAtivo(primeiro.getId(), solicitante.getId()),
                () -> rebaixar(segundo, solicitante));

        assertThat(falhas).isEmpty();
        assertThat(funcionarioRepository.countByPapelAndAtivoTrue(Papel.ADMINISTRADOR)).isEqualTo(1);
        assertThat(funcionarioRepository.findById(terceiro.getId()).orElseThrow().isAtivo()).isTrue();
    }

    @Test
    void reducoesSequenciaisNaoPermitemRemoverOAdministradorRestante() {
        Funcionario primeiro = criarFuncionario(Papel.ADMINISTRADOR, true);
        Funcionario segundo = criarFuncionario(Papel.ADMINISTRADOR, true);
        Funcionario solicitante = criarFuncionario(Papel.FUNCIONARIO, true);

        rebaixar(primeiro, solicitante);
        assertThatThrownBy(() ->
                funcionarioService.alternarAtivo(segundo.getId(), solicitante.getId()))
                .isInstanceOf(RegraNegocioException.class);

        Funcionario terceiro = criarFuncionario(Papel.ADMINISTRADOR, true);
        funcionarioService.alternarAtivo(terceiro.getId(), solicitante.getId());
        assertThatThrownBy(() -> rebaixar(segundo, solicitante))
                .isInstanceOf(RegraNegocioException.class);
        assertThat(funcionarioRepository.countByPapelAndAtivoTrue(Papel.ADMINISTRADOR)).isEqualTo(1);
    }

    @Test
    void promocaoNaoEsperaPeloBloqueioGlobalDasReducoes() throws Exception {
        Funcionario administrador = criarFuncionario(Papel.ADMINISTRADOR, true);
        Funcionario funcionario = criarFuncionario(Papel.FUNCIONARIO, true);
        CountDownLatch bloqueioObtido = new CountDownLatch(1);
        CountDownLatch liberarBloqueio = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<?> bloqueador = executor.submit(() -> new TransactionTemplate(transactionManager)
                    .execute(status -> {
                        funcionarioRepository.lockAdminAccountChanges().orElseThrow();
                        bloqueioObtido.countDown();
                        try {
                            if (!liberarBloqueio.await(10, TimeUnit.SECONDS)) {
                                throw new IllegalStateException("Bloqueio global nao foi liberado");
                            }
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            throw new IllegalStateException("Espera pelo bloqueio interrompida", e);
                        }
                        return null;
                    }));

            assertThat(bloqueioObtido.await(10, TimeUnit.SECONDS)).isTrue();
            Future<Funcionario> promocao = executor.submit(() -> funcionarioService.editar(
                    funcionario.getId(), funcionario.getNome(), funcionario.getCargo(),
                    Papel.ADMINISTRADOR, administrador.getId()));

            Funcionario promovido = promocao.get(5, TimeUnit.SECONDS);
            assertThat(promovido.getPapel()).isEqualTo(Papel.ADMINISTRADOR);
            assertThat(promovido.getVersaoSessao()).isEqualTo(1);
            assertThat(bloqueador.isDone()).isFalse();
        } finally {
            liberarBloqueio.countDown();
            executor.shutdownNow();
            assertThat(executor.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
        }
        assertThat(funcionarioRepository.countByPapelAndAtivoTrue(Papel.ADMINISTRADOR)).isEqualTo(2);
    }

    @Test
    void alteracaoEfetivaDePerfilPersisteEInvalidaTokenAnterior() throws Exception {
        Funcionario administrador = criarFuncionario(Papel.ADMINISTRADOR, true);
        Funcionario alvo = criarFuncionario(Papel.ADMINISTRADOR, true);
        String tokenAntigo = token(alvo);

        funcionarioService.editar(
                alvo.getId(), alvo.getNome(), alvo.getCargo(), Papel.FUNCIONARIO,
                administrador.getId());

        Funcionario persistido = funcionarioRepository.findById(alvo.getId()).orElseThrow();
        assertThat(persistido.getPapel()).isEqualTo(Papel.FUNCIONARIO);
        assertThat(persistido.getVersaoSessao()).isEqualTo(1);
        mockMvc.perform(get("/api/auth/me").header("Authorization", tokenAntigo))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void desativacaoPersisteEInvalidaTokenAnterior() throws Exception {
        Funcionario administrador = criarFuncionario(Papel.ADMINISTRADOR, true);
        Funcionario alvo = criarFuncionario(Papel.ADMINISTRADOR, true);
        String tokenAntigo = token(alvo);

        funcionarioService.alternarAtivo(alvo.getId(), administrador.getId());

        Funcionario persistido = funcionarioRepository.findById(alvo.getId()).orElseThrow();
        assertThat(persistido.isAtivo()).isFalse();
        assertThat(persistido.getVersaoSessao()).isEqualTo(1);
        mockMvc.perform(get("/api/auth/me").header("Authorization", tokenAntigo))
                .andExpect(status().isUnauthorized());
    }

    private void rebaixar(Funcionario alvo, Funcionario solicitante) {
        funcionarioService.editar(
                alvo.getId(), alvo.getNome(), alvo.getCargo(), Papel.FUNCIONARIO,
                solicitante.getId());
    }

    private Funcionario criarFuncionario(Papel papel, boolean ativo) {
        int sequencia = loginSequencia.incrementAndGet();
        return funcionarioRepository.saveAndFlush(Funcionario.builder()
                .nome("Funcionario " + sequencia)
                .cargo("Cargo")
                .login("concorrencia." + sequencia)
                .senha(passwordEncoder.encode(SENHA))
                .papel(papel)
                .ativo(ativo)
                .build());
    }

    private String token(Funcionario funcionario) {
        return "Bearer " + jwtService.gerarToken(
                funcionario.getLogin(), funcionario.getPapel().name(),
                funcionario.getId(), funcionario.getVersaoSessao());
    }

    private void assertUmaOperacaoBloqueada(List<RuntimeException> falhas) {
        assertThat(falhas).hasSize(1);
        assertThat(falhas.get(0)).isInstanceOf(RegraNegocioException.class);
        assertThat(funcionarioRepository.countByPapelAndAtivoTrue(Papel.ADMINISTRADOR)).isEqualTo(1);
    }

    private List<RuntimeException> executarSimultaneamente(Runnable... operacoes) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(operacoes.length);
        CountDownLatch prontos = new CountDownLatch(operacoes.length);
        CountDownLatch inicio = new CountDownLatch(1);
        List<Future<RuntimeException>> tarefas = new ArrayList<>();
        try {
            for (Runnable operacao : operacoes) {
                tarefas.add(executor.submit(() -> {
                    prontos.countDown();
                    if (!inicio.await(10, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Inicio concorrente nao foi liberado");
                    }
                    try {
                        operacao.run();
                        return null;
                    } catch (RuntimeException falha) {
                        return falha;
                    }
                }));
            }
            assertThat(prontos.await(10, TimeUnit.SECONDS)).isTrue();
            inicio.countDown();
            List<RuntimeException> falhas = new ArrayList<>();
            for (Future<RuntimeException> tarefa : tarefas) {
                RuntimeException falha = tarefa.get(20, TimeUnit.SECONDS);
                if (falha != null) falhas.add(falha);
            }
            return falhas;
        } finally {
            inicio.countDown();
            executor.shutdownNow();
            assertThat(executor.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
        }
    }
}
