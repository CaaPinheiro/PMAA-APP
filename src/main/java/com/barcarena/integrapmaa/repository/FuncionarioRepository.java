package com.barcarena.integrapmaa.repository;

import com.barcarena.integrapmaa.model.Funcionario;
import com.barcarena.integrapmaa.model.enums.Papel;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FuncionarioRepository extends JpaRepository<Funcionario, Long> {
    Optional<Funcionario> findByLogin(String login);
    boolean existsByLogin(String login);
    List<Funcionario> findAllByOrderByNome();
    List<Funcionario> findByAtivoTrueOrderByNome();
    long countByPapelAndAtivoTrue(Papel papel);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from Funcionario f where f.id = :id")
    Optional<Funcionario> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from Funcionario f "
            + "where f.id = (select min(anchor.id) from Funcionario anchor)")
    Optional<Funcionario> lockAdminAccountChanges();
}
