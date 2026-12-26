package com.barcarena.integrapmaa;

import com.barcarena.integrapmaa.exception.RecursoNaoEncontradoException;
import com.barcarena.integrapmaa.exception.RegraNegocioException;
import com.barcarena.integrapmaa.model.Agricultor;
import com.barcarena.integrapmaa.model.EntregaAgricultor;
import com.barcarena.integrapmaa.model.Produto;
import com.barcarena.integrapmaa.repository.AgricultorRepository;
import com.barcarena.integrapmaa.repository.EntregaAgricultorRepository;
import com.barcarena.integrapmaa.repository.ProdutoRepository;
import com.barcarena.integrapmaa.service.AgricultorService;
import com.barcarena.integrapmaa.service.ProdutoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:agricultor-dominio-caracterizacao;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.abrir-navegador=false",
        "spring.main.headless=true"
})
class AgricultorDominioCaracterizacaoTest {

    private static final LocalDate VALIDADE = LocalDate.of(2030, 12, 31);

    @Autowired
    private AgricultorService agricultorService;

    @Autowired
    private ProdutoService produtoService;

    @Autowired
    private AgricultorRepository agricultorRepository;

    @Autowired
    private EntregaAgricultorRepository entregaAgricultorRepository;

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Produto macaxeira;
    private Produto banana;

    @BeforeEach
    void preparar() {
        entregaAgricultorRepository.deleteAll();
        agricultorRepository.deleteAll();
        produtoRepository.deleteAll();
        macaxeira = produtoRepository.save(Produto.builder().nome("Macaxeira").precoKg(BigDecimal.valueOf(4.5)).ativo(true).build());
        banana = produtoRepository.save(Produto.builder().nome("Banana").precoKg(BigDecimal.valueOf(3.2)).ativo(true).build());
    }

    @Test
    @DisplayName("cadastro normaliza o CPF mascarado antes de persistir")
    void cadastroNormalizaCpfMascarado() {
        Agricultor salvo = agricultorService.cadastrar(novoAgricultor("Maria da Silva", "680.486.452-24", "DAP-1"));

        assertThat(salvo.getCpf()).isEqualTo("68048645224");
        assertThat(agricultorRepository.findByCpf("68048645224")).isPresent();
    }

    @Test
    @DisplayName("cadastro com CPF fora do padrao lanca RegraNegocioException")
    void cadastroComCpfInvalidoLancaRegraNegocioException() {
        assertThatThrownBy(() -> agricultorService.cadastrar(novoAgricultor("Maria da Silva", "1234567890", "DAP-1")))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("CPF invalido: deve conter exatamente 11 digitos numericos");
        assertThat(agricultorRepository.count()).isZero();
    }

    @Test
    @DisplayName("duplicidade de CPF e detectada sobre o valor normalizado")
    void duplicidadeDeCpfEhDetectadaSobreValorNormalizado() {
        agricultorService.cadastrar(novoAgricultor("Maria da Silva", "680.486.452-24", "DAP-1"));

        assertThatThrownBy(() -> agricultorService.cadastrar(novoAgricultor("Maria da Silva", "68048645224", "DAP-2")))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Ja existe um agricultor cadastrado com o CPF 68048645224");
        assertThat(agricultorRepository.count()).isEqualTo(1L);
    }

    @Test
    @DisplayName("cadastro ignora o id enviado pelo cliente")
    void cadastroIgnoraIdEnviadoPeloCliente() {
        Agricultor dados = novoAgricultor("Maria da Silva", "11122233396", "DAP-1");
        dados.setId(9999L);

        Agricultor salvo = agricultorService.cadastrar(dados);

        assertThat(salvo.getId()).isNotNull().isNotEqualTo(9999L);
    }

    @Test
    @DisplayName("cadastro forca ativo = true mesmo recebendo ativo = false")
    void cadastroForcaAtivoVerdadeiro() {
        Agricultor dados = novoAgricultor("Maria da Silva", "11122233396", "DAP-1");
        dados.setAtivo(false);

        Agricultor salvo = agricultorService.cadastrar(dados);

        assertThat(salvo.isAtivo()).isTrue();
    }

    @Test
    @DisplayName("cadastro sem produtos mantem a colecao vazia")
    void cadastroSemProdutosMantemColecaoVazia() {
        Agricultor salvo = agricultorService.cadastrar(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"));

        assertThat(salvo.getProdutosFornecidos()).isEmpty();
    }

    @Test
    @DisplayName("cadastro com colecao nula mantem a colecao vazia")
    void cadastroComColecaoNulaMantemColecaoVazia() {
        Agricultor dados = novoAgricultor("Maria da Silva", "11122233396", "DAP-1");
        dados.setProdutosFornecidos(null);

        Agricultor salvo = agricultorService.cadastrar(dados);

        assertThat(salvo.getProdutosFornecidos()).isEmpty();
    }

    @Test
    @DisplayName("cadastro com produto ativo cria o vinculo")
    void cadastroComProdutoAtivoCriaVinculo() {
        Agricultor salvo = agricultorService.cadastrar(comProdutos(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira));

        assertThat(ids(salvo)).containsExactly(macaxeira.getId());
    }

    @Test
    @DisplayName("cadastro com varios produtos ativos cria todos os vinculos")
    void cadastroComVariosProdutosAtivosCriaVinculos() {
        Agricultor salvo = agricultorService.cadastrar(comProdutos(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira, banana));

        assertThat(ids(salvo)).containsExactlyInAnyOrder(macaxeira.getId(), banana.getId());
    }

    @Test
    @DisplayName("referencia de produto sem id lanca RegraNegocioException")
    void referenciaDeProdutoSemIdLancaRegraNegocio() {
        Agricultor dados = novoAgricultor("Maria da Silva", "11122233396", "DAP-1");
        Set<Produto> referencias = new LinkedHashSet<>();
        referencias.add(Produto.builder().nome("Produto Fantasma").precoKg(BigDecimal.valueOf(1.0)).build());
        dados.setProdutosFornecidos(referencias);

        assertThatThrownBy(() -> agricultorService.cadastrar(dados))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Referencia de produto sem id");
        assertThat(agricultorRepository.count()).isZero();
    }

    @Test
    @DisplayName("referencia nula dentro da colecao lanca RegraNegocioException")
    void referenciaNulaDentroDaColecaoLancaRegraNegocio() {
        Agricultor dados = novoAgricultor("Maria da Silva", "11122233396", "DAP-1");
        Set<Produto> referencias = new LinkedHashSet<>();
        referencias.add(null);
        dados.setProdutosFornecidos(referencias);

        assertThatThrownBy(() -> agricultorService.cadastrar(dados))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Referencia de produto nao pode ser nula");
        assertThat(agricultorRepository.count()).isZero();
    }

    @Test
    @DisplayName("cadastro com produto inexistente lanca RecursoNaoEncontradoException")
    void cadastroComProdutoInexistenteLancaRecursoNaoEncontrado() {
        Agricultor dados = novoAgricultor("Maria da Silva", "11122233396", "DAP-1");
        Set<Produto> referencias = new LinkedHashSet<>();
        referencias.add(Produto.builder().id(999999L).build());
        dados.setProdutosFornecidos(referencias);

        assertThatThrownBy(() -> agricultorService.cadastrar(dados))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage("Produto nao encontrado: 999999");
        assertThat(agricultorRepository.count()).isZero();
    }

    @Test
    @DisplayName("cadastro com produto inativo lanca RegraNegocioException")
    void cadastroComProdutoInativoLancaRegraNegocio() {
        produtoService.excluir(macaxeira.getId());
        Agricultor dados = comProdutos(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira);

        assertThatThrownBy(() -> agricultorService.cadastrar(dados))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("Produto inativo nao pode ser associado");
        assertThat(agricultorRepository.count()).isZero();
    }

    @Test
    @DisplayName("edicao mantem produto ativo ja vinculado")
    void edicaoMantemProdutoAtivoVinculado() {
        Agricultor criado = agricultorService.cadastrar(comProdutos(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira));

        Agricultor atualizado = editar(criado.getId(),
                comProdutos(novoAgricultor("Maria Souza", "11122233396", "DAP-1"), macaxeira));

        assertThat(ids(atualizado)).containsExactly(macaxeira.getId());
        assertThat(atualizado.getNome()).isEqualTo("Maria Souza");
    }

    @Test
    @DisplayName("edicao adiciona um produto ativo")
    void edicaoAdicionaProdutoAtivo() {
        Agricultor criado = agricultorService.cadastrar(comProdutos(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira));

        Agricultor atualizado = editar(criado.getId(),
                comProdutos(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira, banana));

        assertThat(ids(atualizado)).containsExactlyInAnyOrder(macaxeira.getId(), banana.getId());
    }

    @Test
    @DisplayName("edicao remove o vinculo de um produto ativo omitido")
    void edicaoRemoveProdutoAtivoOmitido() {
        Agricultor criado = agricultorService.cadastrar(comProdutos(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira, banana));

        Agricultor atualizado = editar(criado.getId(),
                comProdutos(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira));

        assertThat(ids(atualizado)).containsExactly(macaxeira.getId());
    }

    @Test
    @DisplayName("edicao preserva o vinculo com produto que foi desativado")
    void edicaoPreservaVinculoComProdutoInativo() {
        Agricultor criado = agricultorService.cadastrar(comProdutos(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira));
        produtoService.excluir(macaxeira.getId());

        Agricultor atualizado = editar(criado.getId(),
                comProdutos(novoAgricultor("Maria Souza", "11122233396", "DAP-1"), macaxeira));

        assertThat(ids(atualizado)).containsExactly(macaxeira.getId());
        assertThat(atualizado.getNome()).isEqualTo("Maria Souza");
    }

    @Test
    @DisplayName("edicao preserva vinculo inativo mesmo quando ele e omitido da colecao")
    void edicaoPreservaVinculoInativoOmitido() {
        Agricultor criado = agricultorService.cadastrar(comProdutos(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira));
        produtoService.excluir(macaxeira.getId());

        Agricultor atualizado = editar(criado.getId(),
                novoAgricultor("Maria da Silva", "11122233396", "DAP-1"));

        assertThat(ids(atualizado)).containsExactly(macaxeira.getId());
        Integer vinculos = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM agricultor_produtos WHERE agricultor_id = ? AND produto_id = ?",
                Integer.class, criado.getId(), macaxeira.getId());
        assertThat(vinculos).isEqualTo(1);
    }

    @Test
    @DisplayName("edicao com colecao vazia nao apaga vinculos inativos preservados")
    void edicaoComColecaoVaziaPreservaInativos() {
        Agricultor criado = agricultorService.cadastrar(comProdutos(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira, banana));
        produtoService.excluir(macaxeira.getId());
        Agricultor dados = novoAgricultor("Maria da Silva", "11122233396", "DAP-1");
        dados.setProdutosFornecidos(new LinkedHashSet<>());

        Agricultor atualizado = editar(criado.getId(), dados);

        assertThat(ids(atualizado)).containsExactly(macaxeira.getId());
    }

    @Test
    @DisplayName("edicao com colecao nula nao apaga vinculos inativos preservados")
    void edicaoComColecaoNulaPreservaInativos() {
        Agricultor criado = agricultorService.cadastrar(comProdutos(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira));
        produtoService.excluir(macaxeira.getId());
        Agricultor dados = novoAgricultor("Maria da Silva", "11122233396", "DAP-1");
        dados.setProdutosFornecidos(null);

        Agricultor atualizado = editar(criado.getId(), dados);

        assertThat(ids(atualizado)).containsExactly(macaxeira.getId());
    }

    @Test
    @DisplayName("edicao rejeita produto inativo que ainda nao estava vinculado")
    void edicaoRejeitaProdutoInativoNaoVinculado() {
        Agricultor criado = agricultorService.cadastrar(comProdutos(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira));
        produtoService.excluir(banana.getId());

        assertThatThrownBy(() -> editar(criado.getId(),
                comProdutos(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira, banana)))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("Produto inativo nao pode ser associado");
        assertThat(ids(agricultorService.buscarPorId(criado.getId()))).containsExactly(macaxeira.getId());
    }

    @Test
    @DisplayName("edicao remove explicitamente um vinculo inativo informado em produtosRemovidos")
    void edicaoRemoveVinculoInativoExplicitamente() {
        Agricultor criado = agricultorService.cadastrar(comProdutos(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira));
        produtoService.excluir(macaxeira.getId());
        Agricultor dados = novoAgricultor("Maria da Silva", "11122233396", "DAP-1");

        Agricultor atualizado = editar(criado.getId(), dados, Set.of(macaxeira.getId()));

        assertThat(atualizado.getProdutosFornecidos()).isEmpty();
        Integer vinculos = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM agricultor_produtos WHERE agricultor_id = ?",
                Integer.class, criado.getId());
        assertThat(vinculos).isZero();
    }

    @Test
    @DisplayName("produtosRemovidos ausente preserva vinculos inativos")
    void produtosRemovidosAusentePreservaInativos() {
        Agricultor criado = agricultorService.cadastrar(comProdutos(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira));
        produtoService.excluir(macaxeira.getId());

        Agricultor atualizado = editar(criado.getId(),
                novoAgricultor("Maria da Silva", "11122233396", "DAP-1"));

        assertThat(ids(atualizado)).containsExactly(macaxeira.getId());
    }

    @Test
    @DisplayName("edicao rejeita remocao de vinculo inexistente")
    void edicaoRejeitaRemocaoDeVinculoInexistente() {
        Agricultor criado = agricultorService.cadastrar(comProdutos(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira));
        produtoService.excluir(banana.getId());
        Agricultor dados = novoAgricultor("Maria da Silva", "11122233396", "DAP-1");

        assertThatThrownBy(() -> editar(criado.getId(), dados, Set.of(banana.getId())))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Vinculo nao encontrado para o produto: " + banana.getId());
        assertThat(ids(agricultorService.buscarPorId(criado.getId()))).containsExactly(macaxeira.getId());
    }

    @Test
    @DisplayName("edicao rejeita remocao de vinculo pertencente a outro agricultor")
    void edicaoRejeitaRemocaoDeVinculoDeOutroAgricultor() {
        agricultorService.cadastrar(comProdutos(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira));
        Agricultor outro = agricultorService.cadastrar(novoAgricultor("Jose Souza", "99988877766", "DAP-2"));
        produtoService.excluir(macaxeira.getId());
        Agricultor dados = novoAgricultor("Jose Souza", "99988877766", "DAP-2");

        assertThatThrownBy(() -> editar(outro.getId(), dados, Set.of(macaxeira.getId())))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Vinculo nao encontrado para o produto: " + macaxeira.getId());
    }

    @Test
    @DisplayName("edicao rejeita remocao de produto ativo por produtosRemovidos")
    void edicaoRejeitaRemocaoDeProdutoAtivo() {
        Agricultor criado = agricultorService.cadastrar(comProdutos(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira));
        Agricultor dados = novoAgricultor("Maria da Silva", "11122233396", "DAP-1");

        assertThatThrownBy(() -> editar(criado.getId(), dados, Set.of(macaxeira.getId())))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("Produto ativo nao pode ser removido");
        assertThat(ids(agricultorService.buscarPorId(criado.getId()))).containsExactly(macaxeira.getId());
    }

    @Test
    @DisplayName("edicao rejeita remover e manter o mesmo produto na mesma requisicao")
    void edicaoRejeitaRemoverEAoMesmoTempoManterProduto() {
        Agricultor criado = agricultorService.cadastrar(comProdutos(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira));
        produtoService.excluir(macaxeira.getId());
        Agricultor dados = comProdutos(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira);

        assertThatThrownBy(() -> editar(criado.getId(), dados, Set.of(macaxeira.getId())))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("Produto nao pode ser removido e mantido na mesma requisicao");
    }

    @Test
    @DisplayName("edicao rejeita produto inexistente")
    void edicaoRejeitaProdutoInexistente() {
        Agricultor criado = agricultorService.cadastrar(comProdutos(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira));
        Set<Produto> referencias = new LinkedHashSet<>();
        referencias.add(macaxeira);
        referencias.add(Produto.builder().id(999999L).build());

        assertThatThrownBy(() -> editar(criado.getId(),
                comProdutos(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"), referencias)))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage("Produto nao encontrado: 999999");
    }

    @Test
    @DisplayName("edicao rejeita referencia de produto sem id")
    void edicaoRejeitaReferenciaSemId() {
        Agricultor criado = agricultorService.cadastrar(comProdutos(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira));
        Set<Produto> referencias = new LinkedHashSet<>();
        referencias.add(Produto.builder().nome("Produto Fantasma").precoKg(BigDecimal.valueOf(1.0)).build());

        assertThatThrownBy(() -> editar(criado.getId(),
                comProdutos(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"), referencias)))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Referencia de produto sem id");
    }

    @Test
    @DisplayName("edicao rejeita referencia nula dentro da colecao")
    void edicaoRejeitaReferenciaNula() {
        Agricultor criado = agricultorService.cadastrar(comProdutos(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira));
        Set<Produto> referencias = new LinkedHashSet<>();
        referencias.add(null);

        assertThatThrownBy(() -> editar(criado.getId(),
                comProdutos(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"), referencias)))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Referencia de produto nao pode ser nula");
    }

    @Test
    @DisplayName("falha de validacao nao provoca atualizacao parcial dos dados")
    void falhaDeValidacaoNaoProvocaAtualizacaoParcial() {
        Agricultor criado = agricultorService.cadastrar(comProdutos(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira));
        Set<Produto> referencias = new LinkedHashSet<>();
        referencias.add(banana);
        referencias.add(Produto.builder().id(999999L).build());
        Agricultor dados = comProdutos(novoAgricultor("Nome Alterado", "11122233396", "DAP-9"), referencias);

        assertThatThrownBy(() -> editar(criado.getId(), dados))
                .isInstanceOf(RecursoNaoEncontradoException.class);

        Agricultor persistido = agricultorService.buscarPorId(criado.getId());
        assertThat(persistido.getNome()).isEqualTo("Maria da Silva");
        assertThat(persistido.getNumeroDap()).isEqualTo("DAP-1");
        assertThat(ids(persistido)).containsExactly(macaxeira.getId());
    }

    @Test
    @DisplayName("edicao nao reativa agricultor excluido")
    void edicaoNaoReativaAgricultorExcluido() {
        Agricultor criado = agricultorService.cadastrar(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"));
        agricultorService.excluir(criado.getId());

        Agricultor atualizado = editar(criado.getId(),
                novoAgricultor("Maria Souza", "11122233396", "DAP-1"));

        assertThat(atualizado.isAtivo()).isFalse();
    }

    @Test
    @DisplayName("edicao mantendo o proprio DAP e permitida")
    void edicaoMantendoProprioDapEhPermitida() {
        Agricultor criado = agricultorService.cadastrar(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"));

        Agricultor atualizado = editar(criado.getId(),
                novoAgricultor("Maria Souza", "11122233396", "DAP-1"));

        assertThat(atualizado.getNumeroDap()).isEqualTo("DAP-1");
        assertThat(atualizado.getNome()).isEqualTo("Maria Souza");
    }

    @Test
    @DisplayName("edicao alterando para um DAP disponivel e permitida")
    void edicaoAlterandoParaDapDisponivelEhPermitida() {
        Agricultor criado = agricultorService.cadastrar(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"));

        Agricultor atualizado = editar(criado.getId(),
                novoAgricultor("Maria da Silva", "11122233396", "DAP-9"));

        assertThat(atualizado.getNumeroDap()).isEqualTo("DAP-9");
    }

    @Test
    @DisplayName("edicao com DAP de outro agricultor lanca RegraNegocioException antes da constraint")
    void edicaoComDapDuplicadaLancaRegraNegocio() {
        agricultorService.cadastrar(novoAgricultor("Primeiro", "11122233396", "DAP-1"));
        Agricultor segundo = agricultorService.cadastrar(novoAgricultor("Segundo", "99988877766", "DAP-2"));

        assertThatThrownBy(() -> editar(segundo.getId(),
                novoAgricultor("Segundo", "99988877766", "DAP-1")))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Ja existe um agricultor com a DAP DAP-1");
        assertThat(agricultorService.buscarPorId(segundo.getId()).getNumeroDap()).isEqualTo("DAP-2");
    }

    @Test
    @DisplayName("edicao invalida por DAP duplicada nao altera os dados existentes")
    void edicaoInvalidaPorDapNaoAlteraDados() {
        agricultorService.cadastrar(novoAgricultor("Primeiro", "11122233396", "DAP-1"));
        Agricultor segundo = agricultorService.cadastrar(
                comProdutos(novoAgricultor("Segundo", "99988877766", "DAP-2"), macaxeira));

        assertThatThrownBy(() -> editar(segundo.getId(),
                comProdutos(novoAgricultor("Nome Alterado", "99988877766", "DAP-1"), banana)))
                .isInstanceOf(RegraNegocioException.class);

        Agricultor persistido = agricultorService.buscarPorId(segundo.getId());
        assertThat(persistido.getNome()).isEqualTo("Segundo");
        assertThat(persistido.getNumeroDap()).isEqualTo("DAP-2");
        assertThat(ids(persistido)).containsExactly(macaxeira.getId());
    }

    @Test
    @DisplayName("exclusao logica preserva as linhas da tabela de vinculo de produtos")
    void exclusaoPreservaVinculosNaTabelaDeJuncao() {
        Agricultor criado = agricultorService.cadastrar(comProdutos(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira));

        agricultorService.excluir(criado.getId());

        Integer vinculos = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM agricultor_produtos WHERE agricultor_id = ?",
                Integer.class, criado.getId());
        assertThat(vinculos).isEqualTo(1);
    }

    @Test
    @DisplayName("desativar produto com agricultores vinculados preserva o vinculo")
    void desativarProdutoComVinculosPreservaVinculo() {
        Agricultor criado = agricultorService.cadastrar(comProdutos(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira));

        produtoService.excluir(macaxeira.getId());

        assertThat(produtoRepository.findById(macaxeira.getId()).orElseThrow().isAtivo()).isFalse();
        assertThat(ids(agricultorService.buscarPorId(criado.getId()))).containsExactly(macaxeira.getId());
        Integer vinculos = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM agricultor_produtos WHERE produto_id = ?",
                Integer.class, macaxeira.getId());
        assertThat(vinculos).isEqualTo(1);
    }

    @Test
    @DisplayName("vinculo removido nao pode ser recriado enquanto o produto estiver inativo")
    void vinculoRemovidoNaoPodeSerRecriadoEnquantoInativo() {
        Agricultor criado = agricultorService.cadastrar(comProdutos(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira));
        produtoService.excluir(macaxeira.getId());
        // Simula um vinculo removido antes da desativacao do produto.
        jdbcTemplate.update("DELETE FROM agricultor_produtos WHERE agricultor_id = ? AND produto_id = ?",
                criado.getId(), macaxeira.getId());

        assertThatThrownBy(() -> editar(criado.getId(),
                comProdutos(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira)))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("Produto inativo nao pode ser associado");
    }

    @Test
    @DisplayName("exclusao repetida mantem o registro inativo e nao duplica")
    void exclusaoRepetidaMantemInativo() {
        Agricultor criado = agricultorService.cadastrar(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"));

        agricultorService.excluir(criado.getId());
        agricultorService.excluir(criado.getId());

        assertThat(agricultorRepository.count()).isEqualTo(1L);
        assertThat(agricultorRepository.findById(criado.getId()).orElseThrow().isAtivo()).isFalse();
    }

    @Test
    @DisplayName("exclusao de id inexistente lanca RecursoNaoEncontradoException")
    void exclusaoDeIdInexistenteLancaRecursoNaoEncontrado() {
        assertThatThrownBy(() -> agricultorService.excluir(999999L))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage("Agricultor nao encontrado: 999999");
    }

    @Test
    @DisplayName("exclusao preserva CPF e dados cadastrais no banco")
    void exclusaoPreservaCpfEDadosCadastrais() {
        Agricultor criado = agricultorService.cadastrar(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"));

        agricultorService.excluir(criado.getId());

        Agricultor persistido = agricultorRepository.findById(criado.getId()).orElseThrow();
        assertThat(persistido.isAtivo()).isFalse();
        assertThat(persistido.getCpf()).isEqualTo("11122233396");
        assertThat(persistido.getNome()).isEqualTo("Maria da Silva");
        assertThat(persistido.getNumeroDap()).isEqualTo("DAP-1");
        assertThat(agricultorRepository.count()).isEqualTo(1L);
    }

    @Test
    @DisplayName("exclusao nao exclui os produtos vinculados")
    void exclusaoNaoExcluiProdutosVinculados() {
        Agricultor criado = agricultorService.cadastrar(comProdutos(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"), macaxeira));

        agricultorService.excluir(criado.getId());

        assertThat(produtoRepository.findById(macaxeira.getId())).isPresent();
        assertThat(produtoRepository.findById(macaxeira.getId()).orElseThrow().isAtivo()).isTrue();
        assertThat(ids(agricultorService.buscarPorId(criado.getId()))).containsExactly(macaxeira.getId());
    }

    @Test
    @DisplayName("exclusao preserva os recebimentos (entregas) relacionados")
    void exclusaoPreservaEntregasRelacionadas() {
        Agricultor criado = agricultorService.cadastrar(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"));
        EntregaAgricultor entrega = entregaAgricultorRepository.save(EntregaAgricultor.builder()
                .agricultor(criado)
                .dataEntrega(LocalDate.of(2026, 1, 15))
                .build());

        agricultorService.excluir(criado.getId());

        assertThat(entregaAgricultorRepository.findById(entrega.getId())).isPresent();
        assertThat(entregaAgricultorRepository.findById(entrega.getId()).orElseThrow()
                .getAgricultor().getId()).isEqualTo(criado.getId());
    }

    @Test
    @DisplayName("busca por id devolve agricultor inativo sem distincao")
    void buscaPorIdDevolveAgricultorInativo() {
        Agricultor criado = agricultorService.cadastrar(novoAgricultor("Maria da Silva", "11122233396", "DAP-1"));
        agricultorService.excluir(criado.getId());

        Agricultor encontrado = agricultorService.buscarPorId(criado.getId());

        assertThat(encontrado.isAtivo()).isFalse();
    }

    @Test
    @DisplayName("listagem retorna apenas ativos ordenados por nome")
    void listagemRetornaAtivosOrdenadosPorNome() {
        agricultorService.cadastrar(novoAgricultor("Zeca", "11122233396", "DAP-1"));
        agricultorService.cadastrar(novoAgricultor("Ana", "99988877766", "DAP-2"));
        Agricultor inativo = agricultorService.cadastrar(novoAgricultor("Bruno", "55544433322", "DAP-3"));
        agricultorService.excluir(inativo.getId());

        assertThat(agricultorService.buscarPaginado(null, 0, 100, "nome", "ASC").getContent())
                .extracting(Agricultor::getNome)
                .containsExactly("Ana", "Zeca");
    }

    @Test
    @DisplayName("busca por id inexistente lanca RecursoNaoEncontradoException")
    void buscaPorIdInexistenteLancaExcecao() {
        assertThatThrownBy(() -> agricultorService.buscarPorId(999999L))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage("Agricultor nao encontrado: 999999");
    }

    private Agricultor novoAgricultor(String nome, String cpf, String numeroDap) {
        return Agricultor.builder()
                .nome(nome)
                .cpf(cpf)
                .numeroDap(numeroDap)
                .validadeDap(VALIDADE)
                .build();
    }

    private Agricultor editar(Long id, Agricultor dados) {
        return editar(id, dados, null);
    }

    private Agricultor editar(Long id, Agricultor dados, Set<Long> produtosRemovidos) {
        return agricultorService.editar(id, dados, produtosRemovidos);
    }

    private Agricultor comProdutos(Agricultor agricultor, Produto... produtos) {
        Set<Produto> conjunto = new LinkedHashSet<>();
        for (Produto produto : produtos) {
            conjunto.add(produto);
        }
        agricultor.setProdutosFornecidos(conjunto);
        return agricultor;
    }

    private Agricultor comProdutos(Agricultor agricultor, Set<Produto> referencias) {
        agricultor.setProdutosFornecidos(referencias);
        return agricultor;
    }

    private Set<Long> ids(Agricultor agricultor) {
        return agricultor.getProdutosFornecidos().stream()
                .map(Produto::getId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }
}
