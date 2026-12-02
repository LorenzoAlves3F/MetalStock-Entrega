package br.com.metalstock.repository;

import java.util.List;
import java.util.Optional;

import br.com.metalstock.entity.Movimentacao;
import br.com.metalstock.enums.StatusMovimentacao;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MovimentacaoRepository extends JpaRepository<Movimentacao, Long> {

    long countByStatus(StatusMovimentacao status);

    @Query("select movimentacao.material.id from Movimentacao movimentacao where movimentacao.id = :id")
    Optional<Long> buscarMaterialId(@Param("id") Long id);

    Page<Movimentacao> findByMaterialId(Long materialId, Pageable paginacao);

    Page<Movimentacao> findByFuncionarioId(Long funcionarioId, Pageable paginacao);

    List<Movimentacao> findByMaterialId(Long materialId);

    List<Movimentacao> findByFuncionarioId(Long funcionarioId);

    boolean existsByMaterialId(Long materialId);

    boolean existsByFuncionarioId(Long funcionarioId);
}
