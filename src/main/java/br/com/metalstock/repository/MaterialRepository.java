package br.com.metalstock.repository;

import java.util.List;
import java.util.Optional;
import java.math.BigDecimal;

import br.com.metalstock.entity.Material;
import br.com.metalstock.enums.StatusMaterial;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MaterialRepository extends JpaRepository<Material, Long> {

    @Query("select m from Material m where m.status <> br.com.metalstock.enums.StatusMaterial.INATIVO "
            + "and m.quantidadeEstoque < m.estoqueMinimo order by m.quantidadeEstoque, m.id")
    Page<Material> buscarEstoqueBaixo(Pageable paginacao);

    @Query("select count(m) from Material m where m.status <> br.com.metalstock.enums.StatusMaterial.INATIVO "
            + "and m.quantidadeEstoque < m.estoqueMinimo")
    long contarEstoqueBaixo();

    @Query("select coalesce(sum(m.quantidadeEstoque * m.custoUnitario), 0) from Material m")
    BigDecimal calcularValorEstoque();

    long countByStatus(StatusMaterial status);

    List<Material> findByNomeContainingIgnoreCase(String nome);

    Page<Material> findByNomeContainingIgnoreCase(String nome, Pageable paginacao);

    boolean existsByCodigoIgnoreCase(String codigo);

    boolean existsByCodigoIgnoreCaseAndIdNot(String codigo, Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select material from Material material where material.id = :id")
    Optional<Material> findByIdForUpdate(@Param("id") Long id);
}
