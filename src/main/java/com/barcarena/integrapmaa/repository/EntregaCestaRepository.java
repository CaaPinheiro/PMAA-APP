package com.barcarena.integrapmaa.repository;

import com.barcarena.integrapmaa.dto.EntregaCestaResumoDTO;
import com.barcarena.integrapmaa.model.EntregaCesta;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface EntregaCestaRepository extends JpaRepository<EntregaCesta, Long> {

    @Query("SELECT DISTINCT e FROM EntregaCesta e " +
           "JOIN FETCH e.beneficiario " +
           "LEFT JOIN FETCH e.registradoPor " +
           "LEFT JOIN FETCH e.itens i " +
           "LEFT JOIN FETCH i.produto " +
           "WHERE e.id = :id")
    Optional<EntregaCesta> buscarComDetalhesPorId(@Param("id") Long id);

    @Query(value = """
            SELECT new com.barcarena.integrapmaa.dto.EntregaCestaResumoDTO(
                e.id, b.id, b.nome, b.responsavel, f.id, f.nome,
                e.dataEntrega, e.quantidadeCestas, COUNT(i.id), COALESCE(SUM(i.quantidadeKg), 0))
            FROM EntregaCesta e
            JOIN e.beneficiario b
            LEFT JOIN e.registradoPor f
            LEFT JOIN e.itens i
            WHERE (:beneficiarioId IS NULL OR b.id = :beneficiarioId)
              AND (:q IS NULL OR
                   function('translate', lower(b.nome), 'áàâãéêíóôõúüçÁÀÂÃÉÊÍÓÔÕÚÜÇ', 'aaaaeeiooouucaaaaeeiooouuc')
                       LIKE concat('%', :q, '%') OR
                   function('translate', lower(b.responsavel), 'áàâãéêíóôõúüçÁÀÂÃÉÊÍÓÔÕÚÜÇ', 'aaaaeeiooouucaaaaeeiooouuc')
                       LIKE concat('%', :q, '%'))
            GROUP BY e.id, b.id, b.nome, b.responsavel, f.id, f.nome,
                     e.dataEntrega, e.quantidadeCestas
            ORDER BY e.dataEntrega DESC, e.id DESC
            """,
            countQuery = """
                    SELECT COUNT(DISTINCT e.id)
                    FROM EntregaCesta e
                    JOIN e.beneficiario b
                    WHERE (:beneficiarioId IS NULL OR b.id = :beneficiarioId)
                      AND (:q IS NULL OR
                           function('translate', lower(b.nome), 'áàâãéêíóôõúüçÁÀÂÃÉÊÍÓÔÕÚÜÇ', 'aaaaeeiooouucaaaaeeiooouuc')
                               LIKE concat('%', :q, '%') OR
                           function('translate', lower(b.responsavel), 'áàâãéêíóôõúüçÁÀÂÃÉÊÍÓÔÕÚÜÇ', 'aaaaeeiooouucaaaaeeiooouuc')
                               LIKE concat('%', :q, '%'))
                    """)
    Page<EntregaCestaResumoDTO> buscarResumosPaginados(
            @Param("beneficiarioId") Long beneficiarioId,
            @Param("q") String q,
            Pageable pageable);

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

    /** Anos com entregas registradas, usados nos filtros do Dashboard. */
    @Query("SELECT DISTINCT YEAR(e.dataEntrega) FROM EntregaCesta e " +
           "ORDER BY YEAR(e.dataEntrega) DESC")
    List<Integer> buscarAnosComRegistros();

    @Query("SELECT e FROM EntregaCesta e " +
           "WHERE MONTH(e.dataEntrega) = :mes AND YEAR(e.dataEntrega) = :ano " +
           "ORDER BY e.dataEntrega DESC, e.id DESC")
    List<EntregaCesta> buscarRecentesNoPeriodo(@Param("mes") int mes,
                                               @Param("ano") int ano,
                                               Pageable limite);
}
