package br.com.metalstock.repository;

import java.util.Optional;

import br.com.metalstock.entity.Funcionario;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FuncionarioRepository extends JpaRepository<Funcionario, Long> {

    long countByAtivoTrue();

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    boolean existsByMatriculaIgnoreCase(String matricula);

    boolean existsByMatriculaIgnoreCaseAndIdNot(String matricula, Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select funcionario from Funcionario funcionario where funcionario.id = :id")
    Optional<Funcionario> findByIdForUpdate(@Param("id") Long id);
}
