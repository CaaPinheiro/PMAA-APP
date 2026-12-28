package com.barcarena.integrapmaa.repository;

import com.barcarena.integrapmaa.model.Pagamento;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PagamentoRepository extends JpaRepository<Pagamento, Long> {
    @EntityGraph(attributePaths = {"itens", "agricultor", "autorizadoPor"})
    List<Pagamento> findAllByOrderByDataPagamentoDescIdDesc();

    @EntityGraph(attributePaths = {"itens", "agricultor", "autorizadoPor"})
    List<Pagamento> findByAgricultorIdOrderByAnoReferenciaDescMesReferenciaDesc(Long agricultorId);

    @EntityGraph(attributePaths = {"itens", "agricultor", "autorizadoPor"})
    Optional<Pagamento> findWithItensById(Long id);

    Optional<Pagamento> findByAgricultorIdAndMesReferenciaAndAnoReferencia(Long agricultorId, int mes, int ano);

    /** Pagamentos de um periodo em uma unica consulta, para consolidacao dos saldos. */
    @EntityGraph(attributePaths = "agricultor")
    List<Pagamento> findByAnoReferenciaAndMesReferencia(int anoReferencia, int mesReferencia);
}
