package br.com.metalstock.config;

import java.math.BigDecimal;

import br.com.metalstock.dto.FuncionarioCriacaoDto;
import br.com.metalstock.dto.MaterialCriacaoDto;
import br.com.metalstock.dto.MaterialStatusDto;
import br.com.metalstock.dto.MovimentacaoCriacaoDto;
import br.com.metalstock.enums.CategoriaMaterial;
import br.com.metalstock.enums.StatusMaterial;
import br.com.metalstock.enums.TipoMovimentacao;
import br.com.metalstock.enums.UnidadeMedida;
import br.com.metalstock.repository.FuncionarioRepository;
import br.com.metalstock.repository.MaterialRepository;
import br.com.metalstock.service.FuncionarioService;
import br.com.metalstock.service.MaterialService;
import br.com.metalstock.service.MovimentacaoService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("demo")
public class DadosDemonstracao implements CommandLineRunner {

    private final MaterialService materiais;
    private final FuncionarioService funcionarios;
    private final MovimentacaoService movimentacoes;
    private final MaterialRepository repositorioMateriais;
    private final FuncionarioRepository repositorioFuncionarios;

    public DadosDemonstracao(MaterialService materiais, FuncionarioService funcionarios,
            MovimentacaoService movimentacoes, MaterialRepository repositorioMateriais,
            FuncionarioRepository repositorioFuncionarios) {
        this.materiais = materiais;
        this.funcionarios = funcionarios;
        this.movimentacoes = movimentacoes;
        this.repositorioMateriais = repositorioMateriais;
        this.repositorioFuncionarios = repositorioFuncionarios;
    }

    @Override
    @Transactional
    public void run(String... argumentos) {

        if (repositorioMateriais.count() != 0 || repositorioFuncionarios.count() != 0) {
            return;
        }
        var ana = funcionarios.criar(new FuncionarioCriacaoDto("Ana Silva", "ana@metalstock.exemplo.com",
                "DEMO-001", "Producao", "Operadora"));
        var bruno = funcionarios.criar(new FuncionarioCriacaoDto("Bruno Souza", "bruno@metalstock.exemplo.com",
                "DEMO-002", "Almoxarifado", "Almoxarife"));
        var chapa = materiais.criar(new MaterialCriacaoDto("DEMO-CH-001", "Chapa de aço carbono",
                "Espessura 3 mm", CategoriaMaterial.MATERIA_PRIMA, UnidadeMedida.QUILOGRAMA,
                new BigDecimal("100"), "Galpao A", new BigDecimal("12.50")));
        var parafuso = materiais.criar(new MaterialCriacaoDto("DEMO-PF-001", "Parafuso sextavado M8",
                null, CategoriaMaterial.COMPONENTE, UnidadeMedida.UNIDADE,
                new BigDecimal("250"), "Prateleira B", new BigDecimal("0.75")));
        var tubo = materiais.criar(new MaterialCriacaoDto("DEMO-TB-001", "Tubo em inspeção",
                null, CategoriaMaterial.MATERIA_PRIMA, UnidadeMedida.METRO,
                new BigDecimal("10"), "Area de inspecao", new BigDecimal("25")));
        movimentacoes.criar(new MovimentacaoCriacaoDto(chapa.id(), bruno.id(), TipoMovimentacao.ENTRADA,
                new BigDecimal("250")));
        movimentacoes.criar(new MovimentacaoCriacaoDto(chapa.id(), ana.id(), TipoMovimentacao.SAIDA,
                new BigDecimal("20")));
        movimentacoes.criar(new MovimentacaoCriacaoDto(parafuso.id(), bruno.id(), TipoMovimentacao.ENTRADA,
                new BigDecimal("200")));
        movimentacoes.criar(new MovimentacaoCriacaoDto(tubo.id(), bruno.id(), TipoMovimentacao.ENTRADA,
                new BigDecimal("30")));
        materiais.alterarStatus(tubo.id(), new MaterialStatusDto(StatusMaterial.EM_INSPECAO));
    }
}
