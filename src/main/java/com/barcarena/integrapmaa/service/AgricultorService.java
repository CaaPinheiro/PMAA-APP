package com.barcarena.integrapmaa.service;

import com.barcarena.integrapmaa.dto.AgricultorAtualizacaoDTO;
import com.barcarena.integrapmaa.dto.AgricultorConsultaDTO;
import com.barcarena.integrapmaa.dto.AgricultorCriacaoDTO;
import com.barcarena.integrapmaa.dto.PaginaAgricultoresDTO;
import com.barcarena.integrapmaa.exception.RecursoNaoEncontradoException;
import com.barcarena.integrapmaa.exception.RegraNegocioException;
import com.barcarena.integrapmaa.mapper.AgricultorMapper;
import com.barcarena.integrapmaa.model.Agricultor;
import com.barcarena.integrapmaa.model.Produto;
import com.barcarena.integrapmaa.repository.AgricultorRepository;
import com.barcarena.integrapmaa.repository.ProdutoRepository;
import com.barcarena.integrapmaa.util.Paginacao;
import com.barcarena.integrapmaa.util.TextoNormalizador;
import com.barcarena.integrapmaa.validation.CpfUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** RF01 - Cadastro de agricultores. */
@Service
@RequiredArgsConstructor
public class AgricultorService {

    private final AgricultorRepository repository;
    private final ProdutoRepository produtoRepository;
    private final AgricultorMapper mapper;

    private static final Map<String, String> CAMPOS_ORDENACAO = Map.of("nome", "nome");

    @Transactional(readOnly = true)
    public PaginaAgricultoresDTO listarPaginadoDTO(String q, Integer page, Integer size,
                                                   String sort, String direction) {
        Page<Agricultor> pagina = buscarPaginado(q, page, size, sort, direction);
        return new PaginaAgricultoresDTO(
                pagina.getContent().stream().map(mapper::toAgricultorDTO).toList(),
                pagina.getNumber(),
                pagina.getSize(),
                pagina.getTotalElements(),
                pagina.getTotalPages(),
                pagina.isFirst(),
                pagina.isLast());
    }

    @Transactional(readOnly = true)
    public AgricultorConsultaDTO buscarPorIdDTO(Long id) {
        return mapper.toAgricultorDTO(buscarPorId(id));
    }

    @Transactional
    public AgricultorConsultaDTO cadastrarDTO(AgricultorCriacaoDTO dto) {
        return mapper.toAgricultorDTO(cadastrar(mapper.toAgricultor(dto)));
    }

    @Transactional
    public AgricultorConsultaDTO editarDTO(Long id, AgricultorAtualizacaoDTO dto) {
        Set<Long> produtosRemovidos = dto.produtosRemovidos() == null
                ? null
                : new LinkedHashSet<>(dto.produtosRemovidos());
        return mapper.toAgricultorDTO(editar(id, mapper.toAgricultor(dto), produtosRemovidos));
    }

    public Agricultor buscarPorId(Long id) {
        return repository.buscarPorIdComProdutos(id)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Agricultor nao encontrado: " + id
                        ));
    }

    @Transactional
    public Agricultor cadastrar(Agricultor dados) {
        String cpf = CpfUtil.normalizar(dados.getCpf());
        if (!CpfUtil.valido(cpf)) {
            throw new RegraNegocioException("CPF invalido: deve conter exatamente 11 digitos numericos");
        }
        if (repository.existsByCpf(cpf)) {
            throw new RegraNegocioException("Ja existe um agricultor cadastrado com o CPF " + cpf);
        }
        if (repository.existsByNumeroDap(dados.getNumeroDap())) {
            throw new RegraNegocioException("Ja existe um agricultor com a DAP " + dados.getNumeroDap());
        }
        dados.setId(null);
        dados.setAtivo(true);
        dados.setCpf(cpf);
        dados.setProdutosFornecidos(resolverProdutosAtivosParaCadastro(dados.getProdutosFornecidos()));
        return repository.save(dados);
    }

    @Transactional
    public Agricultor editar(Long id, Agricultor dados, Set<Long> produtosRemovidos) {
        Agricultor agricultor = buscarPorId(id);
        if (repository.dapJaPertenceAOutroAgricultor(dados.getNumeroDap(), id)) {
            throw new RegraNegocioException("Ja existe um agricultor com a DAP " + dados.getNumeroDap());
        }
        // Resolve os produtos antes de alterar qualquer campo: uma referencia
        // invalida interrompe a operacao sem deixar a entidade parcialmente alterada.
        Set<Produto> produtos = resolverProdutosParaEdicao(agricultor,
                dados.getProdutosFornecidos(), produtosRemovidos);
        agricultor.setNome(dados.getNome());
        agricultor.setEmail(dados.getEmail());
        agricultor.setTelefone(dados.getTelefone());
        agricultor.setNumeroDap(dados.getNumeroDap());
        agricultor.setValidadeDap(dados.getValidadeDap());
        agricultor.setEndereco(dados.getEndereco());
        agricultor.setObservacoes(dados.getObservacoes());
        agricultor.setProdutosFornecidos(produtos);
        return repository.save(agricultor);
    }

    @Transactional
    public void excluir(Long id) {
        Agricultor agricultor = buscarPorId(id);
        agricultor.setAtivo(false);
        repository.save(agricultor);
    }

    /** Converte as referencias recebidas do cliente em entidades gerenciadas. */
    private Set<Produto> resolverProdutosAtivosParaCadastro(Set<Produto> referencias) {
        Set<Long> ids = extrairIds(referencias);
        Map<Long, Produto> carregados = carregarProdutos(ids);
        Set<Produto> produtos = new LinkedHashSet<>();
        for (Long id : ids) {
            Produto produto = carregados.get(id);
            if (!produto.isAtivo()) {
                throw new RegraNegocioException("Produto inativo nao pode ser associado: " + produto.getNome());
            }
            produtos.add(produto);
        }
        return produtos;
    }

    /**
     * Vinculos com produtos inativos ja existentes sao preservados,
     * mesmo quando omitidos da selecao na edicao.
     */
    private Set<Produto> resolverProdutosParaEdicao(Agricultor agricultor,
                                                    Set<Produto> referencias,
                                                    Set<Long> produtosRemovidos) {
        Set<Produto> atuais = agricultor.getProdutosFornecidos();
        Map<Long, Produto> atuaisPorId = atuais.stream()
                .collect(Collectors.toMap(Produto::getId, Function.identity()));
        Set<Long> idsRemovidos = validarRemocoes(produtosRemovidos, atuaisPorId);
        Set<Long> idsEnviados = extrairIds(referencias);
        for (Long id : idsEnviados) {
            if (idsRemovidos.contains(id)) {
                throw new RegraNegocioException(
                        "Produto nao pode ser removido e mantido na mesma requisicao: " + id);
            }
        }
        Map<Long, Produto> carregados = carregarProdutos(idsEnviados);

        Set<Produto> resultado = new LinkedHashSet<>();
        for (Produto atual : atuais) {
            if (!atual.isAtivo() && !idsRemovidos.contains(atual.getId())) {
                resultado.add(atual);
            }
        }
        for (Long id : idsEnviados) {
            Produto produto = carregados.get(id);
            if (!produto.isAtivo() && !atuaisPorId.containsKey(id)) {
                throw new RegraNegocioException("Produto inativo nao pode ser associado: " + produto.getNome());
            }
            resultado.add(produto);
        }
        return resultado;
    }

    /**
     * Valida a remocao explicita: cada id deve ser um vinculo existente deste
     * agricultor com um produto inativo. Vinculos inexistentes, de outro
     * agricultor ou de produto ativo sao rejeitados.
     */
    private Set<Long> validarRemocoes(Set<Long> produtosRemovidos, Map<Long, Produto> atuaisPorId) {
        Set<Long> ids = new LinkedHashSet<>();
        if (produtosRemovidos == null) {
            return ids;
        }
        for (Long id : produtosRemovidos) {
            if (id == null) {
                throw new RegraNegocioException("Referencia de produto removido sem id");
            }
            Produto vinculado = atuaisPorId.get(id);
            if (vinculado == null) {
                throw new RegraNegocioException("Vinculo nao encontrado para o produto: " + id);
            }
            if (vinculado.isAtivo()) {
                throw new RegraNegocioException(
                        "Produto ativo nao pode ser removido por produtosRemovidos: " + vinculado.getNome());
            }
            ids.add(id);
        }
        return ids;
    }

    /** Valida as referencias recebidas e devolve os ids, rejeitando nulos e sem id. */
    private Set<Long> extrairIds(Set<Produto> referencias) {
        Set<Long> ids = new LinkedHashSet<>();
        if (referencias == null) {
            return ids;
        }
        for (Produto referencia : referencias) {
            if (referencia == null) {
                throw new RegraNegocioException("Referencia de produto nao pode ser nula");
            }
            if (referencia.getId() == null) {
                throw new RegraNegocioException("Referencia de produto sem id");
            }
            ids.add(referencia.getId());
        }
        return ids;
    }

    /** Carrega todos os produtos em uma unica consulta e valida a existencia de cada id. */
    private Map<Long, Produto> carregarProdutos(Set<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<Long, Produto> porId = produtoRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Produto::getId, Function.identity()));
        for (Long id : ids) {
            if (!porId.containsKey(id)) {
                throw new RecursoNaoEncontradoException("Produto nao encontrado: " + id);
            }
        }
        return porId;
    }

    /**
     * Consulta paginada somente de agricultores ativos.
     */
    @Transactional(readOnly = true)
    public Page<Agricultor> buscarPaginado(String q, Integer page, Integer size, String sort, String direction) {
        Paginacao.Parametros paginacao = Paginacao.validar(page, size);
        String campo = sort == null ? "nome" : sort.trim();
        if (!CAMPOS_ORDENACAO.containsKey(campo)) {
            throw new RegraNegocioException("Campo de ordenacao invalido: " + campo);
        }
        Sort.Direction direcao = Sort.Direction.fromOptionalString(direction)
                .orElseThrow(() -> new RegraNegocioException("Parametro direction invalido: use ASC ou DESC"));

        String texto = textoOuNulo(q);
        String cpf = cpfDeBusca(texto);
        String termoNormalizado = TextoNormalizador.normalizarBusca(texto);
        Sort ordenacao = Sort.by(direcao, CAMPOS_ORDENACAO.get(campo)).and(Sort.by("id"));
        Pageable pageable = PageRequest.of(paginacao.pagina(), paginacao.tamanho(), ordenacao);

        Page<Long> idsPage = repository.buscarIdsPaginado(termoNormalizado, cpf, pageable);
        List<Long> ids = idsPage.getContent();
        if (ids.isEmpty()) {
            return new PageImpl<>(List.of(), pageable, idsPage.getTotalElements());
        }

        Map<Long, Agricultor> porId = repository.buscarComProdutosPorIds(ids).stream()
                .collect(Collectors.toMap(Agricultor::getId, Function.identity()));
        List<Agricultor> conteudo = ids.stream()
                .map(porId::get)
                .filter(Objects::nonNull)
                .toList();
        return new PageImpl<>(conteudo, pageable, idsPage.getTotalElements());
    }

    private String textoOuNulo(String valor) {
        if (valor == null) {
            return null;
        }
        String texto = valor.trim();
        return texto.isEmpty() ? null : texto;
    }

    /** Extrai os digitos do termo para pesquisa de CPF; apenas CPF completo (11 digitos) filtra por CPF. */
    private String cpfDeBusca(String texto) {
        return CpfUtil.valido(texto) ? CpfUtil.normalizar(texto) : null;
    }
}
