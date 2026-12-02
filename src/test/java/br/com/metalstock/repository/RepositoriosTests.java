package br.com.metalstock.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import br.com.metalstock.entity.Funcionario;
import br.com.metalstock.entity.Material;
import br.com.metalstock.entity.Movimentacao;
import br.com.metalstock.enums.CategoriaMaterial;
import br.com.metalstock.enums.StatusMaterial;
import br.com.metalstock.enums.StatusMovimentacao;
import br.com.metalstock.enums.TipoMovimentacao;
import br.com.metalstock.enums.UnidadeMedida;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@DataJpaTest(showSql = false)
class RepositoriosTests {

    private static final Instant DATA_MOVIMENTACAO = Instant.parse("2026-11-03T20:00:00.123456Z");

    @Autowired
    private MaterialRepository materiais;

    @Autowired
    private FuncionarioRepository funcionarios;

    @Autowired
    private MovimentacaoRepository movimentacoes;

    @Autowired
    private EntityManager gerenciadorEntidades;

    @Autowired
    private PlatformTransactionManager gerenciadorTransacoes;

    @Test
    void devePersistirRelacionamentosDecimaisEnumsEDatas() {
        Material material = materiais.save(novoMaterial("CH-001", "Chapa de aco"));
        Funcionario funcionario = funcionarios.save(novoFuncionario("FUN-001", "ana@exemplo.com"));
        assertThat(material.getQuantidadeEstoque()).isEqualByComparingTo("0");
        assertThat(material.getStatus()).isEqualTo(StatusMaterial.DISPONIVEL);
        assertThat(funcionario.isAtivo()).isTrue();

        material.setQuantidadeEstoque(new BigDecimal("125.375"));
        Movimentacao movimentacao = movimentacoes.saveAndFlush(novaMovimentacao(material, funcionario));
        gerenciadorEntidades.clear();

        Movimentacao encontrada = movimentacoes.findById(movimentacao.getId()).orElseThrow();
        assertThat(encontrada.getMaterial().getId()).isEqualTo(material.getId());
        assertThat(encontrada.getFuncionario().getId()).isEqualTo(funcionario.getId());
        assertThat(encontrada.getQuantidade()).isEqualByComparingTo("125.375");
        assertThat(encontrada.getValorTotal()).isEqualByComparingTo("1567.19");
        assertThat(encontrada.getSaldoAposMovimentacao()).isEqualByComparingTo("125.375");
        assertThat(encontrada.getDataMovimentacao()).isEqualTo(DATA_MOVIMENTACAO);
        assertThat(encontrada.getDataCancelamento()).isNull();
        assertThat(encontrada.getStatus()).isEqualTo(StatusMovimentacao.EFETIVADA);
        assertThat(encontrada.getMaterial().getMovimentacoes())
                .extracting(Movimentacao::getId).containsExactly(movimentacao.getId());
        assertThat(encontrada.getFuncionario().getMovimentacoes())
                .extracting(Movimentacao::getId).containsExactly(movimentacao.getId());
        assertThat(encontrada.getMaterial().getQuantidadeEstoque()).isEqualByComparingTo("125.375");
        assertThat(encontrada.getMaterial().getEstoqueMinimo()).isEqualByComparingTo("10.125");
        assertThat(encontrada.getMaterial().getCustoUnitario()).isEqualByComparingTo("12.50");
        assertThat(encontrada.getFuncionario().getDataCadastro()).isEqualTo(LocalDate.of(2026, 11, 3));

        Object[] valores = (Object[]) gerenciadorEntidades.createNativeQuery(
                "select tipo, status from movimentacoes where id = :id")
                .setParameter("id", movimentacao.getId()).getSingleResult();
        assertThat(valores).containsExactly("ENTRADA", "EFETIVADA");
        Object[] classificacao = (Object[]) gerenciadorEntidades.createNativeQuery(
                "select categoria, unidade_medida, status from materiais where id = :id")
                .setParameter("id", material.getId()).getSingleResult();
        assertThat(classificacao).containsExactly("MATERIA_PRIMA", "QUILOGRAMA", "DISPONIVEL");
    }

    @Test
    void deveBuscarMateriaisPorTrechoDoNomeIgnorandoMaiusculas() {
        Material chapa = materiais.save(novoMaterial("CH-001", "Chapa de aco carbono"));
        Material tubo = materiais.save(novoMaterial("TB-001", "Tubo de ACO"));
        materiais.save(novoMaterial("DS-001", "Disco abrasivo"));
        gerenciadorEntidades.flush();
        gerenciadorEntidades.clear();

        assertThat(materiais.findByNomeContainingIgnoreCase("aCo"))
                .extracting(Material::getId).containsExactlyInAnyOrder(chapa.getId(), tubo.getId());
        assertThat(materiais.findByNomeContainingIgnoreCase("inexistente")).isEmpty();
    }

    @Test
    void deveConsultarCodigoUnicoSemConsiderarCaixaEExcluirOProprioId() {
        Material primeiro = materiais.save(novoMaterial("CH-001", "Chapa"));
        Material segundo = materiais.save(novoMaterial("TB-001", "Tubo"));

        assertThat(materiais.existsByCodigoIgnoreCase("ch-001")).isTrue();
        assertThat(materiais.existsByCodigoIgnoreCase("XX-001")).isFalse();
        assertThat(materiais.existsByCodigoIgnoreCaseAndIdNot("ch-001", primeiro.getId())).isFalse();
        assertThat(materiais.existsByCodigoIgnoreCaseAndIdNot("ch-001", segundo.getId())).isTrue();
    }

    @Test
    void deveConsultarEmailEMatriculaSemConsiderarCaixaEExcluirOProprioId() {
        Funcionario primeiro = funcionarios.save(novoFuncionario("FUN-001", "ana@exemplo.com"));
        Funcionario segundo = funcionarios.save(novoFuncionario("FUN-002", "bia@exemplo.com"));

        assertThat(funcionarios.existsByEmailIgnoreCase("ANA@EXEMPLO.COM")).isTrue();
        assertThat(funcionarios.existsByMatriculaIgnoreCase("fun-001")).isTrue();
        assertThat(funcionarios.existsByEmailIgnoreCase("inexistente@exemplo.com")).isFalse();
        assertThat(funcionarios.existsByMatriculaIgnoreCase("FUN-999")).isFalse();
        assertThat(funcionarios.existsByEmailIgnoreCaseAndIdNot("ANA@EXEMPLO.COM", primeiro.getId()))
                .isFalse();
        assertThat(funcionarios.existsByEmailIgnoreCaseAndIdNot("ANA@EXEMPLO.COM", segundo.getId()))
                .isTrue();
        assertThat(funcionarios.existsByMatriculaIgnoreCaseAndIdNot("fun-001", primeiro.getId()))
                .isFalse();
        assertThat(funcionarios.existsByMatriculaIgnoreCaseAndIdNot("fun-001", segundo.getId()))
                .isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"codigo", "email", "matricula"})
    void deveRejeitarDuplicidadeNoBanco(String campo) {
        materiais.saveAndFlush(novoMaterial("CH-001", "Chapa"));
        funcionarios.saveAndFlush(novoFuncionario("FUN-001", "ana@exemplo.com"));

        assertThatThrownBy(() -> {
            switch (campo) {
                case "codigo" -> materiais.saveAndFlush(novoMaterial("CH-001", "Outra chapa"));
                case "email" -> funcionarios.saveAndFlush(novoFuncionario("FUN-002", "ana@exemplo.com"));
                case "matricula" -> funcionarios.saveAndFlush(novoFuncionario("FUN-001", "bia@exemplo.com"));
                default -> throw new IllegalArgumentException("Campo de teste desconhecido");
            }
        }).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void deveFiltrarHistoricoPorCadaBaseIncluindoMovimentacoesCanceladas() {
        Material chapa = materiais.save(novoMaterial("CH-001", "Chapa"));
        Material tubo = materiais.save(novoMaterial("TB-001", "Tubo"));
        Funcionario ana = funcionarios.save(novoFuncionario("FUN-001", "ana@exemplo.com"));
        Funcionario bia = funcionarios.save(novoFuncionario("FUN-002", "bia@exemplo.com"));
        Movimentacao primeira = movimentacoes.save(novaMovimentacao(chapa, ana));
        Movimentacao cancelada = novaMovimentacao(chapa, bia);
        cancelada.setStatus(StatusMovimentacao.CANCELADA);
        cancelada.setDataCancelamento(DATA_MOVIMENTACAO.plusSeconds(60));
        movimentacoes.save(cancelada);
        Movimentacao terceira = movimentacoes.saveAndFlush(novaMovimentacao(tubo, ana));
        gerenciadorEntidades.clear();

        assertThat(movimentacoes.findByMaterialId(chapa.getId())).extracting(Movimentacao::getId)
                .containsExactlyInAnyOrder(primeira.getId(), cancelada.getId());
        assertThat(movimentacoes.findByFuncionarioId(ana.getId())).extracting(Movimentacao::getId)
                .containsExactlyInAnyOrder(primeira.getId(), terceira.getId());
        assertThat(movimentacoes.findByFuncionarioId(bia.getId())).extracting(Movimentacao::getStatus)
                .containsExactly(StatusMovimentacao.CANCELADA);
        assertThat(movimentacoes.existsByMaterialId(chapa.getId())).isTrue();
        assertThat(movimentacoes.existsByFuncionarioId(bia.getId())).isTrue();
        assertThat(movimentacoes.existsByMaterialId(Long.MAX_VALUE)).isFalse();
        assertThat(movimentacoes.existsByFuncionarioId(Long.MAX_VALUE)).isFalse();
        assertThat(movimentacoes.findByMaterialId(Long.MAX_VALUE)).isEmpty();
        assertThat(movimentacoes.findByFuncionarioId(Long.MAX_VALUE)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"material", "funcionario"})
    void deveImpedirExclusaoDasBasesSemApagarHistoricoCancelado(String base) {
        Material material = materiais.save(novoMaterial("CH-001", "Chapa"));
        Funcionario funcionario = funcionarios.save(novoFuncionario("FUN-001", "ana@exemplo.com"));
        Movimentacao movimentacao = novaMovimentacao(material, funcionario);
        movimentacao.setStatus(StatusMovimentacao.CANCELADA);
        movimentacao.setDataCancelamento(DATA_MOVIMENTACAO.plusSeconds(60));
        movimentacoes.saveAndFlush(movimentacao);
        gerenciadorEntidades.clear();

        assertThatThrownBy(() -> {
            if (base.equals("material")) {
                materiais.deleteById(material.getId());
                materiais.flush();
            } else {
                funcionarios.deleteById(funcionario.getId());
                funcionarios.flush();
            }
        }).isInstanceOf(DataIntegrityViolationException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"material", "funcionario"})
    void deveExigirReferenciasExistentesNaMovimentacao(String base) {
        Material material = materiais.save(novoMaterial("CH-001", "Chapa"));
        Funcionario funcionario = funcionarios.save(novoFuncionario("FUN-001", "ana@exemplo.com"));
        if (base.equals("material")) {
            material = gerenciadorEntidades.getReference(Material.class, Long.MAX_VALUE);
        } else {
            funcionario = gerenciadorEntidades.getReference(Funcionario.class, Long.MAX_VALUE);
        }
        Movimentacao movimentacao = novaMovimentacao(material, funcionario);

        assertThatThrownBy(() -> movimentacoes.saveAndFlush(movimentacao))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void devePreservarSnapshotsAoMudarCustoSaldoEStatusDeCancelamento() {
        Material material = materiais.save(novoMaterial("CH-001", "Chapa"));
        Funcionario funcionario = funcionarios.save(novoFuncionario("FUN-001", "ana@exemplo.com"));
        Movimentacao movimentacao = movimentacoes.saveAndFlush(novaMovimentacao(material, funcionario));
        Instant dataCancelamento = DATA_MOVIMENTACAO.plusSeconds(120);
        material.setCustoUnitario(new BigDecimal("20.00"));
        material.setQuantidadeEstoque(new BigDecimal("90.000"));
        movimentacao.setStatus(StatusMovimentacao.CANCELADA);
        movimentacao.setDataCancelamento(dataCancelamento);
        gerenciadorEntidades.flush();
        gerenciadorEntidades.clear();

        Movimentacao encontrada = movimentacoes.findById(movimentacao.getId()).orElseThrow();
        assertThat(encontrada.getStatus()).isEqualTo(StatusMovimentacao.CANCELADA);
        assertThat(encontrada.getDataCancelamento()).isEqualTo(dataCancelamento);
        assertThat(encontrada.getValorTotal()).isEqualByComparingTo("1567.19");
        assertThat(encontrada.getSaldoAposMovimentacao()).isEqualByComparingTo("125.375");
        assertThat(encontrada.getDataMovimentacao()).isEqualTo(DATA_MOVIMENTACAO);
        assertThat(encontrada.getMaterial().getQuantidadeEstoque()).isEqualByComparingTo("90");
        assertThat(encontrada.getMaterial().getCustoUnitario()).isEqualByComparingTo("20");
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void deveBloquearAcessoConcorrenteAoMesmoMaterialParaEscrita() {
        TransactionTemplate transacoes = new TransactionTemplate(gerenciadorTransacoes);
        Long materialId = transacoes.execute(estado ->
                materiais.saveAndFlush(novoMaterial("LOCK-001", "Material para lock")).getId());

        try (var executor = Executors.newSingleThreadExecutor()) {
            transacoes.executeWithoutResult(estado -> {
                assertThat(materiais.findByIdForUpdate(materialId)).isPresent();

                var concorrente = executor.submit(() -> transacoes.executeWithoutResult(outroEstado -> {
                    gerenciadorEntidades.createNativeQuery("SET LOCK_TIMEOUT 200").executeUpdate();
                    materiais.findByIdForUpdate(materialId);
                }));

                assertThatThrownBy(() -> concorrente.get(10, TimeUnit.SECONDS))
                        .isInstanceOf(ExecutionException.class)
                        .hasCauseInstanceOf(PessimisticLockingFailureException.class);
            });

            transacoes.executeWithoutResult(estado -> {
                assertThat(materiais.findByIdForUpdate(materialId)).isPresent();
                assertThat(materiais.findByIdForUpdate(Long.MAX_VALUE)).isEmpty();
            });
        } finally {
            transacoes.executeWithoutResult(estado -> materiais.deleteById(materialId));
        }
    }

    private Material novoMaterial(String codigo, String nome) {
        return new Material(codigo, nome, "Material de teste", CategoriaMaterial.MATERIA_PRIMA,
                UnidadeMedida.QUILOGRAMA, new BigDecimal("10.125"), "Galpao A",
                new BigDecimal("12.50"));
    }

    private Funcionario novoFuncionario(String matricula, String email) {
        return new Funcionario("Ana Silva", email, matricula, "Producao", "Operadora",
                LocalDate.of(2026, 11, 3));
    }

    private Movimentacao novaMovimentacao(Material material, Funcionario funcionario) {
        return new Movimentacao(material, funcionario, TipoMovimentacao.ENTRADA,
                new BigDecimal("125.375"), DATA_MOVIMENTACAO, new BigDecimal("1567.19"),
                new BigDecimal("125.375"));
    }
}
