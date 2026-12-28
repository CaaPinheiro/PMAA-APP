package com.barcarena.integrapmaa.service;

import com.barcarena.integrapmaa.dto.EntregaCestaCriacaoDTO;
import com.barcarena.integrapmaa.dto.EntregaCestaDetalheDTO;
import com.barcarena.integrapmaa.dto.EntregaCestaResumoDTO;
import com.barcarena.integrapmaa.dto.PaginaEntregaCestaDTO;
import com.barcarena.integrapmaa.exception.RecursoNaoEncontradoException;
import com.barcarena.integrapmaa.exception.RegraNegocioException;
import com.barcarena.integrapmaa.mapper.EntregaCestaMapper;
import com.barcarena.integrapmaa.model.*;
import com.barcarena.integrapmaa.repository.*;
import com.barcarena.integrapmaa.util.Paginacao;
import com.barcarena.integrapmaa.util.PrecisaoDecimal;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.Locale;

/** RF04 - Registro da entrega de cestas as entidades beneficiarias. */
@Service
@RequiredArgsConstructor
public class EntregaCestaService {

    private final EntregaCestaRepository entregaRepository;
    private final BeneficiarioRepository beneficiarioRepository;
    private final ProdutoRepository produtoRepository;
    private final FuncionarioRepository funcionarioRepository;
    private final EntregaCestaMapper mapper;

    @Transactional(readOnly = true)
    public PaginaEntregaCestaDTO listar(Long beneficiarioId, String busca, Integer page, Integer size) {
        Paginacao.Parametros paginacao = Paginacao.validar(page, size);
        Pageable pageable = PageRequest.of(paginacao.pagina(), paginacao.tamanho());
        Page<EntregaCestaResumoDTO> resultados = entregaRepository.buscarResumosPaginados(
                beneficiarioId, normalizarBusca(busca), pageable);
        return new PaginaEntregaCestaDTO(
                resultados.getContent(),
                resultados.getNumber(),
                resultados.getSize(),
                resultados.getTotalElements(),
                resultados.getTotalPages(),
                resultados.isFirst(),
                resultados.isLast());
    }

    /**
     * Converte a quantidade de cestas em inteiro somente após validar que o
     * valor representado é positivo, integral e cabe em um {@code int}.
     */
    private Integer quantidadeCestasIntegral(BigDecimal valor) {
        if (valor.signum() <= 0) {
            throw new RegraNegocioException("A quantidade de cestas deve ser maior que zero");
        }
        if (valor.stripTrailingZeros().scale() > 0) {
            throw new RegraNegocioException("A quantidade de cestas deve ser um numero inteiro");
        }
        if (valor.compareTo(BigDecimal.valueOf(Integer.MAX_VALUE)) > 0) {
            throw new RegraNegocioException(
                    "A quantidade de cestas nao pode ultrapassar " + Integer.MAX_VALUE);
        }
        return valor.intValueExact();
    }

    private String normalizarBusca(String busca) {
        if (busca == null || busca.isBlank()) {
            return null;
        }
        return Normalizer.normalize(busca.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT);
    }

    public EntregaCesta buscarPorId(Long id) {
        return entregaRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Entrega de cesta nao encontrada: " + id));
    }

    @Transactional(readOnly = true)
    public EntregaCestaDetalheDTO buscarPorIdDTO(Long id) {
        EntregaCesta entrega = entregaRepository.buscarComDetalhesPorId(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Entrega de cesta nao encontrada: " + id));
        return mapper.toDetalheDTO(entrega);
    }

    @Transactional
    public EntregaCestaDetalheDTO registrarDTO(EntregaCestaCriacaoDTO dados, String loginUsuario) {
        EntregaCesta salva = registrar(dados, loginUsuario);
        EntregaCesta comDetalhes = entregaRepository.buscarComDetalhesPorId(salva.getId())
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Entrega de cesta nao encontrada: " + salva.getId()));
        return mapper.toDetalheDTO(comDetalhes);
    }

    @Transactional
    public EntregaCesta registrar(EntregaCestaCriacaoDTO dados, String loginUsuario) {
        if (dados.beneficiario() == null || dados.beneficiario().id() == null) {
            throw new RegraNegocioException("Informe a entidade beneficiaria");
        }
        if (dados.dataEntrega() == null) {
            throw new RegraNegocioException("Informe a data da entrega");
        }
        if (dados.dataEntrega().isAfter(LocalDate.now())) {
            throw new RegraNegocioException("A data da entrega nao pode ser futura");
        }
        if (dados.quantidadeCestas() == null) {
            throw new RegraNegocioException("Informe a quantidade de cestas");
        }
        Integer quantidadeCestas = quantidadeCestasIntegral(dados.quantidadeCestas());
        if (dados.itens() == null || dados.itens().isEmpty()) {
            throw new RegraNegocioException("A cesta deve conter pelo menos um item");
        }

        Beneficiario beneficiario = beneficiarioRepository.findById(dados.beneficiario().id())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Beneficiario nao encontrado"));
        if (!beneficiario.isAtivo()) {
            throw new RegraNegocioException(
                    "Não é possível registrar a entrega: o beneficiário está inativo.");
        }

        Funcionario responsavel = funcionarioRepository.findByLogin(loginUsuario)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Funcionario nao encontrado"));

        EntregaCesta entrega = EntregaCesta.builder()
                .beneficiario(beneficiario)
                .registradoPor(responsavel)
                .dataEntrega(dados.dataEntrega())
                .quantidadeCestas(quantidadeCestas)
                .build();

        for (EntregaCestaCriacaoDTO.ItemCriacao item : dados.itens()) {
            if (item.produto() == null || item.produto().id() == null) {
                throw new RegraNegocioException("Selecione o produto de cada item");
            }
            if (item.quantidadeKg() == null || item.quantidadeKg().signum() <= 0) {
                throw new RegraNegocioException("A quantidade de cada item deve ser maior que zero");
            }
            Produto produto = produtoRepository.findById(item.produto().id())
                    .orElseThrow(() -> new RecursoNaoEncontradoException(
                            "Produto nao encontrado: " + item.produto().id()));
            if (!produto.isAtivo()) {
                throw new RegraNegocioException(
                        "Não é possível registrar a entrega: o produto " + produto.getNome() + " está inativo.");
            }

            ItemEntregaCesta novo = new ItemEntregaCesta();
            novo.setProduto(produto);
            BigDecimal quantidade = item.quantidadeKg().setScale(
                    PrecisaoDecimal.ESCALA_QUANTIDADE,
                    PrecisaoDecimal.ARREDONDAMENTO_QUANTIDADE);
            if (quantidade.signum() <= 0) {
                throw new RegraNegocioException("A quantidade de cada item deve ser maior que zero");
            }
            novo.setQuantidadeKg(quantidade);
            novo.setEntregaCesta(entrega);
            entrega.getItens().add(novo);
        }

        return entregaRepository.save(entrega);
    }

    @Transactional
    public void excluir(Long id) {
        entregaRepository.delete(buscarPorId(id));
    }
}
