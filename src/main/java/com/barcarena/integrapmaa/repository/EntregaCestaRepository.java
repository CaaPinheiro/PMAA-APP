package com.barcarena.integrapmaa.repository;

import com.barcarena.integrapmaa.model.EntregaCesta;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface EntregaCestaRepository extends JpaRepository<EntregaCesta, Long> {

    List<EntregaCesta> findAllByOrderByDataEntregaDescIdDesc();

    List<EntregaCesta> findByBeneficiarioIdOrderByDataEntregaDescIdDesc(Long beneficiarioId);

    @Query("SELECT e FROM EntregaCesta e " +
           "WHERE MONTH(e.dataEntrega) = :mes AND YEAR(e.dataEntrega) = :ano " +
           "ORDER BY e.beneficiario.nome, e.dataEntrega")
    List<EntregaCesta> buscarPorPeriodo(@Param("mes") int mes, @Param("ano") int ano);

    /** Indica se ha entrega no periodo, usado para o periodo inicial do Dashboard. */
    @Query("SELECT CASE WHEN COUNT(e) > 0 THEN true ELSE false END FROM EntregaCesta e " +
           "WHERE MONTH(e.dataEntrega) = :mes AND YEAR(e.dataEntrega) = :ano")
    boolean existeMovimentacaoNoPeriodo(@Param("mes") int mes, @Param("ano") int ano);

    /** Data da entrega mais recente, usada para o periodo inicial do Dashboard. */
    @Query("SELECT MAX(e.dataEntrega) FROM EntregaCesta e")
    LocalDate buscarDataMaisRecente();

    @Query("SELECT e FROM EntregaCesta e " +
           "WHERE MONTH(e.dataEntrega) = :mes AND YEAR(e.dataEntrega) = :ano " +
           "ORDER BY e.dataEntrega DESC, e.id DESC")
    List<EntregaCesta> buscarRecentesNoPeriodo(@Param("mes") int mes,
                                               @Param("ano") int ano,
                                               Pageable limite);
}
