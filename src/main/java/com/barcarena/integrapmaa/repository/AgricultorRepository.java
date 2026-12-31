package com.barcarena.integrapmaa.repository;

import com.barcarena.integrapmaa.model.Agricultor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface AgricultorRepository extends JpaRepository<Agricultor, Long> {
    Optional<Agricultor> findByCpf(String cpf);
    List<Agricultor> findByAtivoTrueOrderByNome();
    boolean existsByCpf(String cpf);
    boolean existsByNumeroDap(String numeroDap);

    @Query("""
            select case when count(a) > 0 then true else false end
            from Agricultor a
            where a.numeroDap = :numeroDap and a.id <> :id
            """)
    boolean dapJaPertenceAOutroAgricultor(@Param("numeroDap") String numeroDap, @Param("id") Long id);
    long countByAtivoTrue();

    /**
     * Consulta paginada somente de agricultores ativos,
     * com filtro (nome, DAP e CPF) aplicada no banco.
     */
    @Query(value = """
            select a.id from Agricultor a
            where a.ativo = true
              and (:q is null or (
                    function('translate', lower(a.nome), 'áàâãéêíóôõúüçÁÀÂÃÉÊÍÓÔÕÚÜÇ', 'aaaaeeiooouucaaaaeeiooouuc')
                        like concat('%', :q, '%')
                 or function('translate', lower(a.numeroDap), 'áàâãéêíóôõúüçÁÀÂÃÉÊÍÓÔÕÚÜÇ', 'aaaaeeiooouucaaaaeeiooouuc')
                        like concat('%', :q, '%')
                 or (:cpf is not null and a.cpf like concat('%', :cpf, '%'))
              ))
            """,
            countQuery = """
            select count(a.id) from Agricultor a
            where a.ativo = true
              and (:q is null or (
                    function('translate', lower(a.nome), 'áàâãéêíóôõúüçÁÀÂÃÉÊÍÓÔÕÚÜÇ', 'aaaaeeiooouucaaaaeeiooouuc')
                        like concat('%', :q, '%')
                 or function('translate', lower(a.numeroDap), 'áàâãéêíóôõúüçÁÀÂÃÉÊÍÓÔÕÚÜÇ', 'aaaaeeiooouucaaaaeeiooouuc')
                        like concat('%', :q, '%')
                 or (:cpf is not null and a.cpf like concat('%', :cpf, '%'))
              ))
            """)
    Page<Long> buscarIdsPaginado(@Param("q") String q,
                                 @Param("cpf") String cpf,
                                 Pageable pageable);

    /** Carrega os agricultores da pagina com os produtos em uma unica consulta. */
    @EntityGraph(attributePaths = "produtosFornecidos")
    @Query("select distinct a from Agricultor a where a.id in :ids")
    List<Agricultor> buscarComProdutosPorIds(@Param("ids") Collection<Long> ids);

    @EntityGraph(attributePaths = "produtosFornecidos")
    @Query("select a from Agricultor a where a.id = :id")
    Optional<Agricultor> buscarPorIdComProdutos(@Param("id") Long id);
}
