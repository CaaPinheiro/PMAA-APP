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

    private Produto criarProduto(String nome, boolean ativo) {
        return produtoRepository.save(Produto.builder()
                .nome(nome)
                .precoKg(new BigDecimal("5.00"))
                .ativo(ativo)
                .build());
    }

    private EntregaCesta salvarEntregaExistente(Beneficiario entidade, Produto produto) {
        EntregaCesta entrega = EntregaCesta.builder()
                .beneficiario(entidade)
                .registradoPor(funcionario)
                .dataEntrega(LocalDate.now())
                .quantidadeCestas(1)
                .build();
        ItemEntregaCesta item = new ItemEntregaCesta();
        item.setProduto(produto);
        item.setQuantidadeKg(new BigDecimal("2.000"));
        item.setEntregaCesta(entrega);
        entrega.getItens().add(item);
        return entregaRepository.save(entrega);
    }

    private Map<String, Object> payload(Long beneficiarioId, Long... produtoIds) {
        List<Map<String, Object>> itens = new ArrayList<>();
        for (Long produtoId : produtoIds) {
            itens.add(Map.of(
                    "produto", Map.of("id", produtoId),
                    "quantidadeKg", 2.0));
        }
        return Map.of(
                "beneficiario", Map.of("id", beneficiarioId),
                "dataEntrega", LocalDate.now().toString(),
                "quantidadeCestas", 1,
                "itens", itens);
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
