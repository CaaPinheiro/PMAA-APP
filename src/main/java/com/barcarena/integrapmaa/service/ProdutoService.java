package com.barcarena.integrapmaa.service;

import com.barcarena.integrapmaa.exception.RecursoNaoEncontradoException;
import com.barcarena.integrapmaa.exception.RegraNegocioException;
import com.barcarena.integrapmaa.model.Produto;
import com.barcarena.integrapmaa.repository.ProdutoRepository;
import com.barcarena.integrapmaa.util.TextoNormalizador;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** RF03 - Cadastro de produtos. */
@Service
@RequiredArgsConstructor
public class ProdutoService {

    private static final String MENSAGEM_NOME_DUPLICADO =
            "Já existe um produto cadastrado com este nome.";

    private final ProdutoRepository repository;

    public List<Produto> listarAtivos() {
        return listarAtivos(null);
    }

    public List<Produto> listarAtivos(String termo) {
        String normalizado = TextoNormalizador.normalizarBusca(termo);
        if (normalizado == null) {
            return repository.findByAtivoTrueOrderByNome();
        }
        return repository.findByAtivoTrueAndNomeNormalizadoContainingOrderByNome(normalizado);
    }

    public Produto buscarPorId(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Produto nao encontrado: " + id));
    }

    @Transactional
    public Produto cadastrar(Produto produto) {
        String nomeNormalizado = normalizarNomeObrigatorio(produto.getNome());
        if (repository.existsByNomeNormalizado(nomeNormalizado)) {
            throw new RegraNegocioException(MENSAGEM_NOME_DUPLICADO);
        }

        produto.setId(null);
        produto.setAtivo(true);
        produto.setNomeNormalizado(nomeNormalizado);
        return salvar(produto);
    }

    @Transactional
    public Produto editar(Long id, Produto dados) {
        Produto produto = buscarPorId(id);
        String nomeNormalizado = normalizarNomeObrigatorio(dados.getNome());
        if (repository.existsByNomeNormalizadoAndIdNot(nomeNormalizado, id)) {
            throw new RegraNegocioException(MENSAGEM_NOME_DUPLICADO);
        }

        produto.setNome(dados.getNome());
        produto.setPrecoKg(dados.getPrecoKg());
        produto.setNomeNormalizado(nomeNormalizado);
        return salvar(produto);
    }

    private String normalizarNomeObrigatorio(String nome) {
        String normalizado = TextoNormalizador.normalizar(nome);
        if (normalizado.isBlank()) {
            throw new RegraNegocioException("Informe o nome do produto");
        }
        return normalizado;
    }

    private Produto salvar(Produto produto) {
        try {
            return repository.saveAndFlush(produto);
        } catch (DataIntegrityViolationException ex) {
            throw new RegraNegocioException(MENSAGEM_NOME_DUPLICADO);
        }
    }

    /**
     * Exclusao logica: o produto some do catalogo mas permanece nas
     * entregas ja registradas, preservando o historico.
     */
    @Transactional
    public void excluir(Long id) {
        Produto produto = buscarPorId(id);
        produto.setAtivo(false);
        repository.save(produto);
    }
}
