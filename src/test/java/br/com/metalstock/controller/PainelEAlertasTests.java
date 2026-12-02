package br.com.metalstock.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.math.BigDecimal;

import br.com.metalstock.dto.FuncionarioCriacaoDto;
import br.com.metalstock.dto.MaterialAtualizacaoDto;
import br.com.metalstock.dto.MaterialCriacaoDto;
import br.com.metalstock.dto.MaterialStatusDto;
import br.com.metalstock.dto.MovimentacaoCriacaoDto;
import br.com.metalstock.enums.CategoriaMaterial;
import br.com.metalstock.enums.StatusMaterial;
import br.com.metalstock.enums.TipoMovimentacao;
import br.com.metalstock.enums.UnidadeMedida;
import br.com.metalstock.repository.FuncionarioRepository;
import br.com.metalstock.repository.MaterialRepository;
import br.com.metalstock.repository.MovimentacaoRepository;
import br.com.metalstock.service.FuncionarioService;
import br.com.metalstock.service.MaterialService;
import br.com.metalstock.service.MovimentacaoService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:metalstock-alertas;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@AutoConfigureMockMvc
class PainelEAlertasTests {

    @Autowired private MockMvc mvc;
    @Autowired private MaterialService materiais;
    @Autowired private FuncionarioService funcionarios;
    @Autowired private MovimentacaoService movimentacoes;
    @Autowired private MaterialRepository repositorioMateriais;
    @Autowired private FuncionarioRepository repositorioFuncionarios;
    @Autowired private MovimentacaoRepository repositorioMovimentacoes;
    @Autowired private PlatformTransactionManager transacoes;

    @BeforeEach
    @AfterEach
    void limpar() {
        new TransactionTemplate(transacoes).executeWithoutResult(estado -> {
            repositorioMovimentacoes.deleteAllInBatch();
            repositorioMateriais.deleteAllInBatch();
            repositorioFuncionarios.deleteAllInBatch();
        });
    }

    @Test
    void deveRetornarIndicadoresZeradosEBancoSemAlertas() throws Exception {
        mvc.perform(get("/api/painel")).andExpect(status().isOk())
                .andExpect(jsonPath("$.materiais").value(0))
                .andExpect(jsonPath("$.valorEstoque").value(0))
                .andExpect(jsonPath("$.alertasEstoque").value(0))
                .andExpect(jsonPath("$.funcionariosAtivos").value(0));
        mvc.perform(get("/api/alertas/estoque")).andExpect(status().isOk())
                .andExpect(content().json("[]")).andExpect(header().string("X-Total-Registros", "0"));
    }

    @Test
    void deveGerarAtualizarResolverEReabrirAlertaPelasMovimentacoes() throws Exception {
        Long material = criarMaterial("AL-001", "10");
        Long funcionario = criarFuncionario();
        mvc.perform(get("/api/alertas/estoque")).andExpect(jsonPath("$[0].nivel").value("CRITICO"))
                .andExpect(jsonPath("$[0].quantidadeReposicao").value(10))
                .andExpect(jsonPath("$[0].material").doesNotExist());
        movimentar(material, funcionario, TipoMovimentacao.ENTRADA, "5");
        mvc.perform(get("/api/alertas/estoque")).andExpect(jsonPath("$[0].nivel").value("ATENCAO"))
                .andExpect(jsonPath("$[0].quantidadeReposicao").value(5));
        movimentar(material, funcionario, TipoMovimentacao.ENTRADA, "5");
        mvc.perform(get("/api/alertas/estoque")).andExpect(content().json("[]"));
        Long retirada = movimentar(material, funcionario, TipoMovimentacao.SAIDA, "3");
        mvc.perform(get("/api/alertas/estoque")).andExpect(jsonPath("$[0].quantidadeEstoque").value(7));
        movimentacoes.cancelar(retirada);
        mvc.perform(get("/api/alertas/estoque")).andExpect(content().json("[]"));
        mvc.perform(get("/api/painel")).andExpect(jsonPath("$.valorEstoque").value(125))
                .andExpect(jsonPath("$.movimentacoesEfetivadas").value(2))
                .andExpect(jsonPath("$.alertasEstoque").value(0));
    }

    @Test
    void deveIgnorarInativosEManterMateriaisEmInspecao() throws Exception {
        Long material = criarMaterial("AL-001", "10");
        materiais.alterarStatus(material, new MaterialStatusDto(StatusMaterial.INATIVO));
        mvc.perform(get("/api/alertas/estoque")).andExpect(content().json("[]"));
        materiais.alterarStatus(material, new MaterialStatusDto(StatusMaterial.EM_INSPECAO));
        mvc.perform(get("/api/alertas/estoque")).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("EM_INSPECAO"));
        mvc.perform(get("/api/painel")).andExpect(jsonPath("$.materiaisEmInspecao").value(1))
                .andExpect(jsonPath("$.alertasEstoque").value(1));
    }

    @Test
    void deveRecalcularAoAlterarMinimoSemGerarHistoricoArtificial() throws Exception {
        Long material = criarMaterial("AL-001", "0");
        mvc.perform(get("/api/alertas/estoque")).andExpect(content().json("[]"));
        materiais.atualizar(material, new MaterialAtualizacaoDto("AL-001", "Chapa", null,
                CategoriaMaterial.MATERIA_PRIMA, UnidadeMedida.QUILOGRAMA, BigDecimal.TEN,
                "Galpao A", new BigDecimal("12.50")));
        mvc.perform(get("/api/alertas/estoque")).andExpect(jsonPath("$[0].quantidadeReposicao").value(10));
        mvc.perform(get("/api/painel")).andExpect(jsonPath("$.movimentacoesEfetivadas").value(0));
    }

    @Test
    void devePriorizarEstoqueZeradoEPaginarAlertas() throws Exception {
        Long primeiro = criarMaterial("AL-001", "10");
        Long segundo = criarMaterial("AL-002", "10");
        movimentar(primeiro, criarFuncionario(), TipoMovimentacao.ENTRADA, "5");
        mvc.perform(get("/api/alertas/estoque?tamanho=1"))
                .andExpect(header().string("X-Total-Registros", "2"))
                .andExpect(header().string("X-Total-Paginas", "2"))
                .andExpect(jsonPath("$[0].materialId").value(segundo));
        mvc.perform(get("/api/alertas/estoque?pagina=1&tamanho=1"))
                .andExpect(jsonPath("$[0].materialId").value(primeiro));
    }

    @ParameterizedTest
    @ValueSource(strings = {"pagina=-1", "tamanho=0", "tamanho=101", "pagina=abc"})
    void deveValidarPaginacaoDeAlertas(String parametros) throws Exception {
        mvc.perform(get("/api/alertas/estoque?" + parametros)).andExpect(status().isBadRequest());
    }

    @Test
    void deveDisponibilizarFrontendEArquivosEstaticos() throws Exception {
        mvc.perform(get("/index.html")).andExpect(status().isOk())
                .andExpect(resultado -> org.assertj.core.api.Assertions.assertThat(
                        resultado.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8))
                        .contains("Gestão de estoque"));
        mvc.perform(get("/assets/app.js")).andExpect(status().isOk());
        mvc.perform(get("/assets/app.css")).andExpect(status().isOk());
        mvc.perform(get("/metalstock/index.html").contextPath("/metalstock")).andExpect(status().isOk());
    }

    private Long criarMaterial(String codigo, String minimo) {
        return materiais.criar(new MaterialCriacaoDto(codigo, "Chapa", null, CategoriaMaterial.MATERIA_PRIMA,
                UnidadeMedida.QUILOGRAMA, new BigDecimal(minimo), "Galpao A", new BigDecimal("12.50"))).id();
    }

    private Long criarFuncionario() {
        return funcionarios.criar(new FuncionarioCriacaoDto("Ana", "ana@exemplo.com", "AL-001", "Producao", "Operadora")).id();
    }

    private Long movimentar(Long material, Long funcionario, TipoMovimentacao tipo, String quantidade) {
        return movimentacoes.criar(new MovimentacaoCriacaoDto(material, funcionario, tipo, new BigDecimal(quantidade))).id();
    }
}
