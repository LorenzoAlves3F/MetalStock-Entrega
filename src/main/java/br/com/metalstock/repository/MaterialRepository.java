package br.com.metalstock.repository;

import java.util.List;
import java.util.Optional;

import br.com.metalstock.entity.Material;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MaterialRepository extends JpaRepository<Material, Long> {

    List<Material> findByNomeContainingIgnoreCase(String nome);

    Page<Material> findByNomeContainingIgnoreCase(String nome, Pageable paginacao);

    boolean existsByCodigoIgnoreCase(String codigo);

    boolean existsByCodigoIgnoreCaseAndIdNot(String codigo, Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select material from Material material where material.id = :id")
    Optional<Material> findByIdForUpdate(@Param("id") Long id);
}
