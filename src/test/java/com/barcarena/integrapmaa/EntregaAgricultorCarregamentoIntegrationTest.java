package com.barcarena.integrapmaa;

import com.barcarena.integrapmaa.dto.ConsultaEntregaAgricultorDTO;
import com.barcarena.integrapmaa.dto.EntregaAgricultorCriacaoDTO;
import com.barcarena.integrapmaa.dto.PaginaEntregasAgricultorDTO;
import com.barcarena.integrapmaa.dto.ProdutoReferenciaDTO;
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
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifica que a listagem paginada e o detalhamento de recebimentos carregam
 * o responsável (registradoPor) junto com os demais relacionamentos, sem
 * consultas adicionais por registro.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:entrega-agricultor-carregamento;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.generate_statistics=true",
        "app.abrir-navegador=false",
        "spring.main.headless=true"
})
class EntregaAgricultorCarregamentoIntegrationTest {

    @Autowired
    private EntregaAgricultorService service;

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
    private Agricultor agricultor;
    private Produto produto;

    @BeforeEach
    void preparar() {
        pagamentoRepository.deleteAll();
        entregaRepository.deleteAll();
        agricultorRepository.deleteAll();
        produtoRepository.deleteAll();
        funcionarioRepository.deleteAll();

        recebedor = funcionarioRepository.save(Funcionario.builder()
                .nome("Recebedor Carregamento").cargo("Recebedor").login("recebedor.carregamento")
                .senha("hash").papel(Papel.FUNCIONARIO).ativo(true).build());
        agricultor = agricultorRepository.save(Agricultor.builder()
                .nome("Agricultor Carregamento").cpf("11122233396").numeroDap("DAP-CARREGAMENTO")
                .validadeDap(LocalDate.of(2030, 12, 31)).ativo(true).build());
        produto = produtoRepository.save(Produto.builder()
                .nome("Macaxeira").precoKg(new BigDecimal("4.50")).ativo(true).build());
    }

    @Test
    @DisplayName("listagem paginada carrega registradoPor sem consultas por registro")
    void listagemCarregaResponsavelSemConsultasExtras() {
        for (int indice = 0; indice < 5; indice++) {
            registrarEntrega(LocalDate.of(2026, 5, 10).plusDays(indice));
        }

        Statistics estatisticas = estatisticas();
        estatisticas.clear();
        PaginaEntregasAgricultorDTO pagina = service.listarDTO(
                null, null, null, null, 0, 10, "dataEntrega", "DESC");
        long consultas = estatisticas.getPrepareStatementCount();

        assertThat(pagina.content()).hasSize(5);
        assertThat(pagina.content()).allSatisfy(item ->
                assertThat(item.registradoPor().nome()).isEqualTo("Recebedor Carregamento"));
        // count + ids + carga em lote com fetch join
        assertThat(consultas).isLessThanOrEqualTo(4);
    }

    @Test
    @DisplayName("detalhe carrega registradoPor e os dados exibidos no comprovante")
    void detalheCarregaResponsavelEDadosDoComprovante() {
        Long id = registrarEntrega(LocalDate.of(2026, 5, 10));

        Statistics estatisticas = estatisticas();
        estatisticas.clear();
        ConsultaEntregaAgricultorDTO detalhe = service.buscarPorIdDTO(id);
        long consultas = estatisticas.getPrepareStatementCount();

        assertThat(consultas).isLessThanOrEqualTo(1);
        assertThat(detalhe.id()).isEqualTo(id);
        assertThat(detalhe.dataEntrega()).isEqualTo(LocalDate.of(2026, 5, 10));
        assertThat(detalhe.registradoPor().nome()).isEqualTo("Recebedor Carregamento");
        assertThat(detalhe.registradoPor().cargo()).isEqualTo("Recebedor");
        assertThat(detalhe.agricultor().nome()).isEqualTo("Agricultor Carregamento");
        assertThat(detalhe.itens()).hasSize(1);
        assertThat(detalhe.itens().get(0).produto().nome()).isEqualTo("Macaxeira");
        assertThat(detalhe.itens().get(0).quantidadeKg()).isEqualByComparingTo("2.000");
        assertThat(detalhe.itens().get(0).precoPraticado()).isEqualByComparingTo("4.50");
    }

    private Statistics estatisticas() {
        return entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
    }

    private Long registrarEntrega(LocalDate data) {
        List<EntregaAgricultorCriacaoDTO.ItemCriacao> itens = new ArrayList<>();
        itens.add(new EntregaAgricultorCriacaoDTO.ItemCriacao(
                new ProdutoReferenciaDTO(produto.getId()), new BigDecimal("2.000")));
        return service.registrarDTO(new EntregaAgricultorCriacaoDTO(
                new EntregaAgricultorCriacaoDTO.AgricultorReferencia(agricultor.getId()),
                data,
                itens), recebedor.getLogin()).id();
    }
}
