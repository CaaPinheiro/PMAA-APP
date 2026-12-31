package com.barcarena.integrapmaa.repository;

import com.barcarena.integrapmaa.model.EntregaAgricultor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface EntregaAgricultorRepository extends JpaRepository<EntregaAgricultor, Long> {

    List<EntregaAgricultor> findAllByOrderByDataEntregaDescIdDesc();

    List<EntregaAgricultor> findByAgricultorIdOrderByDataEntregaDescIdDesc(Long agricultorId);

    @Query("SELECT e FROM EntregaAgricultor e " +
           "WHERE e.agricultor.id = :agricultorId " +
           "AND MONTH(e.dataEntrega) = :mes AND YEAR(e.dataEntrega) = :ano " +
           "ORDER BY e.dataEntrega")
    List<EntregaAgricultor> buscarPorAgricultorNoPeriodo(@Param("agricultorId") Long agricultorId,
                                                         @Param("mes") int mes,
                                                         @Param("ano") int ano);

    @Query("SELECT e FROM EntregaAgricultor e " +
           "WHERE MONTH(e.dataEntrega) = :mes AND YEAR(e.dataEntrega) = :ano " +
           "ORDER BY e.agricultor.nome, e.dataEntrega")
    List<EntregaAgricultor> buscarPorPeriodo(@Param("mes") int mes, @Param("ano") int ano);

    /**
     * Entregas do periodo já com itens, produtos, agricultor e responsável
     * carregados, usada pela consolidação de saldos para evitar consultas por
     * entrega.
     */
    @Query("""
            select distinct e from EntregaAgricultor e
            left join fetch e.itens i
            left join fetch i.produto
            left join fetch e.agricultor
            left join fetch e.registradoPor
            where MONTH(e.dataEntrega) = :mes AND YEAR(e.dataEntrega) = :ano
            order by e.agricultor.nome, e.dataEntrega
            """)
    List<EntregaAgricultor> buscarPorPeriodoComItens(@Param("mes") int mes, @Param("ano") int ano);

    /** Indica se ha recebimento no periodo, usado para o periodo inicial do Dashboard. */
    @Query("SELECT CASE WHEN COUNT(e) > 0 THEN true ELSE false END FROM EntregaAgricultor e " +
           "WHERE MONTH(e.dataEntrega) = :mes AND YEAR(e.dataEntrega) = :ano")
    boolean existeMovimentacaoNoPeriodo(@Param("mes") int mes, @Param("ano") int ano);

    /** Data do recebimento mais recente, usada para o periodo inicial do Dashboard. */
    @Query("SELECT MAX(e.dataEntrega) FROM EntregaAgricultor e")
    LocalDate buscarDataMaisRecente();

    @Query("SELECT DISTINCT YEAR(e.dataEntrega) FROM EntregaAgricultor e " +
           "ORDER BY YEAR(e.dataEntrega) DESC")
    List<Integer> buscarAnosComRegistros();

    @Query("SELECT e FROM EntregaAgricultor e " +
           "WHERE MONTH(e.dataEntrega) = :mes AND YEAR(e.dataEntrega) = :ano " +
           "ORDER BY e.dataEntrega DESC, e.id DESC")
    List<EntregaAgricultor> buscarRecentesNoPeriodo(@Param("mes") int mes,
                                                    @Param("ano") int ano,
                                                    Pageable limite);

    /**
     * Consulta paginada com filtros opcionais aplicados no banco.
     */
    @Query(value = """
            select e.id from EntregaAgricultor e
            left join e.registradoPor r
            where (:agricultorId is null or e.agricultor.id = :agricultorId)
              and (:dataInicial is null or e.dataEntrega >= :dataInicial)
              and (:dataFinal is null or e.dataEntrega <= :dataFinal)
              and (:q is null or (
                    function('translate', lower(e.agricultor.nome), 'áàâãéêíóôõúüçÁÀÂÃÉÊÍÓÔÕÚÜÇ', 'aaaaeeiooouucaaaaeeiooouuc')
                        like concat('%', :q, '%')
                 or lower(e.agricultor.cpf) like concat('%', :q, '%')
                 or function('translate', lower(e.agricultor.numeroDap), 'áàâãéêíóôõúüçÁÀÂÃÉÊÍÓÔÕÚÜÇ', 'aaaaeeiooouucaaaaeeiooouuc')
                        like concat('%', :q, '%')
                 or function('translate', lower(coalesce(r.nome, '')), 'áàâãéêíóôõúüçÁÀÂÃÉÊÍÓÔÕÚÜÇ', 'aaaaeeiooouucaaaaeeiooouuc')
                        like concat('%', :q, '%')
              ))
            """,
            countQuery = """
            select count(e.id) from EntregaAgricultor e
            left join e.registradoPor r
            where (:agricultorId is null or e.agricultor.id = :agricultorId)
              and (:dataInicial is null or e.dataEntrega >= :dataInicial)
              and (:dataFinal is null or e.dataEntrega <= :dataFinal)
              and (:q is null or (
                    function('translate', lower(e.agricultor.nome), 'áàâãéêíóôõúüçÁÀÂÃÉÊÍÓÔÕÚÜÇ', 'aaaaeeiooouucaaaaeeiooouuc')
                        like concat('%', :q, '%')
                 or lower(e.agricultor.cpf) like concat('%', :q, '%')
                 or function('translate', lower(e.agricultor.numeroDap), 'áàâãéêíóôõúüçÁÀÂÃÉÊÍÓÔÕÚÜÇ', 'aaaaeeiooouucaaaaeeiooouuc')
                        like concat('%', :q, '%')
                 or function('translate', lower(coalesce(r.nome, '')), 'áàâãéêíóôõúüçÁÀÂÃÉÊÍÓÔÕÚÜÇ', 'aaaaeeiooouucaaaaeeiooouuc')
                        like concat('%', :q, '%')
              ))
            """)
    Page<Long> buscarIdsPaginado(@Param("agricultorId") Long agricultorId,
                                 @Param("dataInicial") LocalDate dataInicial,
                                 @Param("dataFinal") LocalDate dataFinal,
                                 @Param("q") String q,
                                 Pageable pageable);

    /** Carrega os recebimentos da pagina com os itens em uma unica consulta. */
    @Query("""
            select distinct e from EntregaAgricultor e
            left join fetch e.itens i
            left join fetch i.produto
            left join fetch e.agricultor a
            left join fetch a.produtosFornecidos
            left join fetch e.registradoPor
            where e.id in :ids
            """)
    List<EntregaAgricultor> buscarComItensPorIds(@Param("ids") Collection<Long> ids);

    @Query("""
            select distinct e from EntregaAgricultor e
            left join fetch e.itens i
            left join fetch i.produto
            left join fetch e.agricultor a
            left join fetch a.produtosFornecidos
            left join fetch e.registradoPor
            where e.id = :id
            """)
    Optional<EntregaAgricultor> buscarComDetalhesPorId(@Param("id") Long id);
}
