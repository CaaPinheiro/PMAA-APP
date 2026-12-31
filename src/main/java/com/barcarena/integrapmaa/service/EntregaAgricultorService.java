package com.barcarena.integrapmaa.service;

import com.barcarena.integrapmaa.dto.ConsultaEntregaAgricultorDTO;
import com.barcarena.integrapmaa.dto.EntregaAgricultorCriacaoDTO;
import com.barcarena.integrapmaa.dto.PaginaEntregasAgricultorDTO;
import com.barcarena.integrapmaa.exception.RecursoNaoEncontradoException;
import com.barcarena.integrapmaa.exception.RegraNegocioException;
import com.barcarena.integrapmaa.mapper.EntregaAgricultorMapper;
import com.barcarena.integrapmaa.model.*;
import com.barcarena.integrapmaa.repository.*;
import com.barcarena.integrapmaa.util.Paginacao;
import com.barcarena.integrapmaa.util.PrecisaoDecimal;
import com.barcarena.integrapmaa.util.TextoNormalizador;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/** RF06 - Registro do recebimento de produtos dos agricultores. */
@Service
@RequiredArgsConstructor
public class EntregaAgricultorService {

    private static final Map<String, String> CAMPOS_ORDENACAO = Map.of(
            "dataEntrega", "dataEntrega",
            "id", "id",
            "agricultorNome", "agricultor.nome",
            "registradoPorNome", "registradoPor.nome");

    private final EntregaAgricultorRepository entregaRepository;
    private final AgricultorRepository agricultorRepository;
    private final ProdutoRepository produtoRepository;
    private final FuncionarioRepository funcionarioRepository;
    private final PagamentoRepository pagamentoRepository;
    private final EntregaAgricultorMapper mapper;

    public List<EntregaAgricultor> listarTodas() {
        return entregaRepository.findAllByOrderByDataEntregaDescIdDesc();
    }

    public List<EntregaAgricultor> listarPorAgricultor(Long agricultorId) {
        return entregaRepository.findByAgricultorIdOrderByDataEntregaDescIdDesc(agricultorId);
    }

    /**
     * Consulta paginada com filtros opcionais.
     */
    @Transactional(readOnly = true)
    public Page<EntregaAgricultor> buscarPaginado(Long agricultorId,
                                                  LocalDate dataInicial,
                                                  LocalDate dataFinal,
                                                  String q,
                                                  Integer page,
                                                  Integer size,
                                                  String sort,
                                                  String direction) {
        return buscarPaginado(agricultorId, dataInicial, dataFinal, null, null,
                q, page, size, sort, direction);
    }

    @Transactional(readOnly = true)
    public Page<EntregaAgricultor> buscarPaginado(Long agricultorId,
                                                  LocalDate dataInicial,
                                                  LocalDate dataFinal,
                                                  Integer mes,
                                                  Integer ano,
                                                  String q,
                                                  Integer page,
                                                  Integer size,
                                                  String sort,
                                                  String direction) {
        Paginacao.Parametros paginacao = Paginacao.validar(page, size);
        if (dataInicial != null && dataFinal != null && dataInicial.isAfter(dataFinal)) {
            throw new RegraNegocioException("Data inicial nao pode ser posterior a data final");
        }

        LocalDate inicio = dataInicial;
        LocalDate fim = dataFinal;
        if ((mes == null) != (ano == null)) {
            throw new RegraNegocioException("Informe mes e ano juntos, ou nenhum dos dois");
        }
        if (mes != null) {
            validarPeriodo(mes, ano);
            YearMonth periodo = YearMonth.of(ano, mes);
            LocalDate inicioPeriodo = periodo.atDay(1);
            LocalDate fimPeriodo = periodo.atEndOfMonth();
            inicio = inicio == null || inicioPeriodo.isAfter(inicio) ? inicioPeriodo : inicio;
            fim = fim == null || fimPeriodo.isBefore(fim) ? fimPeriodo : fim;
            if (inicio.isAfter(fim)) {
                throw new RegraNegocioException("Data inicial nao pode ser posterior a data final");
            }
        }

        String campo = sort == null ? "dataEntrega" : sort.trim();
        if (!CAMPOS_ORDENACAO.containsKey(campo)) {
            throw new RegraNegocioException("Campo de ordenacao invalido: " + campo);
        }
        Sort.Direction direcao = Sort.Direction.fromOptionalString(direction)
                .orElseThrow(() -> new RegraNegocioException("Parametro direction invalido: use ASC ou DESC"));

        Sort ordenacao = "id".equals(campo)
                ? Sort.by(direcao, "id")
                : Sort.by(direcao, CAMPOS_ORDENACAO.get(campo)).and(Sort.by(direcao, "id"));
        Pageable pageable = PageRequest.of(paginacao.pagina(), paginacao.tamanho(), ordenacao);

        Page<Long> idsPage = entregaRepository.buscarIdsPaginado(
                agricultorId, inicio, fim, TextoNormalizador.normalizarBusca(q), pageable);
        List<Long> ids = idsPage.getContent();
        if (ids.isEmpty()) {
            return new PageImpl<>(List.of(), pageable, idsPage.getTotalElements());
        }

        Map<Long, EntregaAgricultor> porId = entregaRepository.buscarComItensPorIds(ids).stream()
                .collect(Collectors.toMap(EntregaAgricultor::getId, Function.identity()));
        List<EntregaAgricultor> conteudo = ids.stream()
                .map(porId::get)
                .filter(Objects::nonNull)
                .toList();
        return new PageImpl<>(conteudo, pageable, idsPage.getTotalElements());
    }

    @Transactional(readOnly = true)
    public PaginaEntregasAgricultorDTO listarDTO(Long agricultorId,
                                                 LocalDate dataInicial,
                                                 LocalDate dataFinal,
                                                 String q,
                                                 Integer page,
                                                 Integer size,
                                                 String sort,
                                                 String direction) {
        return listarDTO(agricultorId, dataInicial, dataFinal, null, null,
                q, page, size, sort, direction);
    }

    @Transactional(readOnly = true)
    public PaginaEntregasAgricultorDTO listarDTO(Long agricultorId,
                                                 LocalDate dataInicial,
                                                 LocalDate dataFinal,
                                                 Integer mes,
                                                 Integer ano,
                                                 String q,
                                                 Integer page,
                                                 Integer size,
                                                 String sort,
                                                 String direction) {
        Page<ConsultaEntregaAgricultorDTO> pagina = buscarPaginadoDTO(
                agricultorId, dataInicial, dataFinal, mes, ano,
                q, page, size, sort, direction);
        return new PaginaEntregasAgricultorDTO(
                pagina.getContent(),
                pagina.getNumber(),
                pagina.getSize(),
                pagina.getTotalElements(),
                pagina.getTotalPages(),
                pagina.isFirst(),
                pagina.isLast());
    }

    @Transactional(readOnly = true)
    public Page<ConsultaEntregaAgricultorDTO> buscarPaginadoDTO(Long agricultorId,
                                                                 LocalDate dataInicial,
                                                                 LocalDate dataFinal,
                                                                 String q,
                                                                 Integer page,
                                                                 Integer size,
                                                                 String sort,
                                                                 String direction) {
        return buscarPaginadoDTO(agricultorId, dataInicial, dataFinal, null, null,
                q, page, size, sort, direction);
    }

    @Transactional(readOnly = true)
    public Page<ConsultaEntregaAgricultorDTO> buscarPaginadoDTO(Long agricultorId,
                                                                 LocalDate dataInicial,
                                                                 LocalDate dataFinal,
                                                                 Integer mes,
                                                                 Integer ano,
                                                                 String q,
                                                                 Integer page,
                                                                 Integer size,
                                                                 String sort,
                                                                 String direction) {
        return buscarPaginado(agricultorId, dataInicial, dataFinal, mes, ano,
                q, page, size, sort, direction)
                .map(mapper::toConsultaDTO);
    }

    private void validarPeriodo(int mes, int ano) {
        if (mes < 1 || mes > 12) {
            throw new RegraNegocioException("Mes invalido: " + mes);
        }
        if (ano < 2000 || ano > 2100) {
            throw new RegraNegocioException("Ano invalido: " + ano);
        }
    }

    private String textoOuNulo(String valor) {
        if (valor == null) {
            return null;
        }
        String texto = valor.trim();
        return texto.isEmpty() ? null : texto;
    }

    public EntregaAgricultor buscarPorId(Long id) {
        return entregaRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Entrega nao encontrada: " + id));
    }

    @Transactional(readOnly = true)
    public ConsultaEntregaAgricultorDTO buscarPorIdDTO(Long id) {
        EntregaAgricultor entrega = entregaRepository.buscarComDetalhesPorId(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Entrega nao encontrada: " + id));
        return mapper.toConsultaDTO(entrega);
    }

    @Transactional
    public EntregaAgricultor registrar(EntregaAgricultorCriacaoDTO dados, String loginUsuario) {
        if (dados.agricultor() == null || dados.agricultor().id() == null) {
            throw new RegraNegocioException("Informe o agricultor da entrega");
        }
        if (dados.dataEntrega() == null) {
            throw new RegraNegocioException("Informe a data da entrega");
        }
        if (dados.itens() == null || dados.itens().isEmpty()) {
            throw new RegraNegocioException("A entrega deve conter pelo menos um item");
        }

        Agricultor agricultor = agricultorRepository.findById(dados.agricultor().id())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Agricultor nao encontrado"));

        bloquearSePeriodoJaPago(agricultor.getId(),
                dados.dataEntrega().getMonthValue(),
                dados.dataEntrega().getYear());

        EntregaAgricultor entrega = EntregaAgricultor.builder()
                .agricultor(agricultor)
                .dataEntrega(dados.dataEntrega())
                .registradoPor(funcionarioRepository.findByLogin(loginUsuario).orElse(null))
                .build();

        for (EntregaAgricultorCriacaoDTO.ItemCriacao item : dados.itens()) {
            if (item.produto() == null || item.produto().id() == null) {
                throw new RegraNegocioException("Selecione o produto de cada item");
            }
            if (item.quantidadeKg() == null || item.quantidadeKg().signum() <= 0) {
                throw new RegraNegocioException("A quantidade de cada item deve ser maior que zero");
            }
            Produto produto = produtoRepository.findById(item.produto().id())
                    .orElseThrow(() -> new RecursoNaoEncontradoException(
                            "Produto nao encontrado: " + item.produto().id()));

            ItemEntregaAgricultor novo = new ItemEntregaAgricultor();
            novo.setProduto(produto);
            BigDecimal quantidade = item.quantidadeKg().setScale(
                    PrecisaoDecimal.ESCALA_QUANTIDADE,
                    PrecisaoDecimal.ARREDONDAMENTO_QUANTIDADE);
            if (quantidade.signum() <= 0) {
                throw new RegraNegocioException("A quantidade de cada item deve ser maior que zero");
            }
            novo.setQuantidadeKg(quantidade);
            // Congela o preco vigente: reajustes futuros nao alteram o passado.
            novo.setPrecoPraticado(produto.getPrecoKg().setScale(
                    PrecisaoDecimal.ESCALA_PRECO));
            novo.setEntregaAgricultor(entrega);
            entrega.getItens().add(novo);
        }

        return entregaRepository.save(entrega);
    }

    @Transactional
    public ConsultaEntregaAgricultorDTO registrarDTO(EntregaAgricultorCriacaoDTO dados, String loginUsuario) {
        EntregaAgricultor salva = registrar(dados, loginUsuario);
        EntregaAgricultor comDetalhes = entregaRepository.buscarComDetalhesPorId(salva.getId())
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Entrega nao encontrada: " + salva.getId()));
        return mapper.toConsultaDTO(comDetalhes);
    }

    @Transactional
    public void excluir(Long id) {
        EntregaAgricultor entrega = buscarPorId(id);
        bloquearSePeriodoJaPago(entrega.getAgricultor().getId(),
                entrega.getDataEntrega().getMonthValue(),
                entrega.getDataEntrega().getYear());
        entregaRepository.delete(entrega);
    }

    /** Um periodo ja pago nao pode receber nem perder entregas. */
    private void bloquearSePeriodoJaPago(Long agricultorId, int mes, int ano) {
        pagamentoRepository.findByAgricultorIdAndMesReferenciaAndAnoReferencia(agricultorId, mes, ano)
                .ifPresent(p -> {
                    throw new RegraNegocioException(
                            "O pagamento de " + mes + "/" + ano + " deste agricultor ja foi autorizado. "
                          + "As entregas do periodo nao podem mais ser alteradas.");
                });
    }
}
