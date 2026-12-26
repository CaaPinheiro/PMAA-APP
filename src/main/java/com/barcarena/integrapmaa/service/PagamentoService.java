package com.barcarena.integrapmaa.service;

import com.barcarena.integrapmaa.dto.SaldoMensal;
import com.barcarena.integrapmaa.exception.RecursoNaoEncontradoException;
import com.barcarena.integrapmaa.exception.RegraNegocioException;
import com.barcarena.integrapmaa.model.Agricultor;
import com.barcarena.integrapmaa.model.Funcionario;
import com.barcarena.integrapmaa.model.ItemPagamento;
import com.barcarena.integrapmaa.model.Pagamento;
import com.barcarena.integrapmaa.repository.FuncionarioRepository;
import com.barcarena.integrapmaa.repository.PagamentoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Autorizacao do pagamento do saldo mensal (RF05 + RF07).
 * Somente administradores autorizam, e cada agricultor pode ter apenas
 * um pagamento por periodo de referencia.
 */
@Service
@RequiredArgsConstructor
public class PagamentoService {

    private final PagamentoRepository pagamentoRepository;
    private final FuncionarioRepository funcionarioRepository;
    private final SaldoService saldoService;
    private final AgricultorService agricultorService;

    public List<Pagamento> listarTodos() {
        return pagamentoRepository.findAllByOrderByDataPagamentoDescIdDesc();
    }

    public List<Pagamento> listarPorAgricultor(Long agricultorId) {
        return pagamentoRepository.findByAgricultorIdOrderByAnoReferenciaDescMesReferenciaDesc(agricultorId);
    }

    public Pagamento buscarPorId(Long id) {
        return pagamentoRepository.findWithItensById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Pagamento nao encontrado: " + id));
    }

    @Transactional
    public Pagamento autorizar(Long agricultorId, int mes, int ano, String loginUsuario) {
        if (agricultorId == null) {
            throw new RegraNegocioException("Informe o agricultor da autorizacao");
        }
        if (mes < 1 || mes > 12) {
            throw new RegraNegocioException("Mes invalido: " + mes);
        }
        if (ano < 2000 || ano > 2100) {
            throw new RegraNegocioException("Ano invalido: " + ano);
        }

        pagamentoRepository.findByAgricultorIdAndMesReferenciaAndAnoReferencia(agricultorId, mes, ano)
                .ifPresent(p -> {
                    throw new RegraNegocioException(
                            "O pagamento deste agricultor para " + mes + "/" + ano + " ja foi autorizado.");
                });

        Funcionario responsavel = funcionarioRepository.findByLogin(loginUsuario)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Funcionario nao encontrado"));

        if (!responsavel.isAdministrador()) {
            throw new RegraNegocioException("Apenas administradores podem autorizar pagamentos");
        }

        SaldoMensal saldo = saldoService.calcular(agricultorId, mes, ano);

        if (saldo.totalEntregas() == 0) {
            throw new RegraNegocioException(
                    "Nenhuma entrega registrada para este agricultor em " + mes + "/" + ano + ".");
        }

        Agricultor agricultor = agricultorService.buscarPorId(agricultorId);

        Pagamento pagamento = Pagamento.builder()
                .agricultor(agricultor)
                .autorizadoPor(responsavel)
                .mesReferencia(mes)
                .anoReferencia(ano)
                .valorTotal(saldo.valorTotal())
                .quantidadeTotalKg(saldo.quantidadeTotalKg())
                .totalEntregas(saldo.totalEntregas())
                .dataPagamento(LocalDate.now())
                .itens(new ArrayList<>())
                .build();

        saldo.itens().forEach(item -> pagamento.getItens().add(ItemPagamento.builder()
                .pagamento(pagamento)
                .produtoId(item.produtoId())
                .nomeProduto(item.produto())
                .quantidadeKg(item.quantidadeKg())
                .precoUnitario(item.precoUnitario())
                .subtotal(item.subtotal())
                .build()));

        return pagamentoRepository.save(pagamento);
    }

    /** Cancela a autorizacao, reabrindo o periodo para correcoes. */
    @Transactional
    public void cancelar(Long id) {
        pagamentoRepository.delete(buscarPorId(id));
    }
}
