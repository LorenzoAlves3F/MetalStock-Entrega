package br.com.metalstock.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.stream.Stream;

import br.com.metalstock.dto.FuncionarioAtualizacaoDto;
import br.com.metalstock.dto.FuncionarioCriacaoDto;
import br.com.metalstock.dto.MaterialAtualizacaoDto;
import br.com.metalstock.dto.MaterialCriacaoDto;
import br.com.metalstock.entity.Material;
import br.com.metalstock.entity.Movimentacao;
import br.com.metalstock.enums.CategoriaMaterial;
import br.com.metalstock.enums.StatusMovimentacao;
import br.com.metalstock.enums.TipoMovimentacao;
import br.com.metalstock.enums.UnidadeMedida;
import br.com.metalstock.repository.FuncionarioRepository;
import br.com.metalstock.repository.MaterialRepository;
import br.com.metalstock.repository.MovimentacaoRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:metalstock-crud;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@AutoConfigureMockMvc
@Import(CrudBasesTests.TempoTestes.class)
class CrudBasesTests {

    private static final Instant AGORA = Instant.parse("2026-11-16T01:30:00Z");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JsonMapper json;

    @Autowired
    private MaterialRepository materiais;

    @Autowired
    private FuncionarioRepository funcionarios;

    @Autowired
    private MovimentacaoRepository movimentacoes;

    @Autowired
    private PlatformTransactionManager gerenciadorTransacoes;

    @BeforeEach
    @AfterEach
    void limparBanco() {
        new TransactionTemplate(gerenciadorTransacoes).executeWithoutResult(estado -> {
            movimentacoes.deleteAllInBatch();
            materiais.deleteAllInBatch();
            funcionarios.deleteAllInBatch();
        });
    }

    @Test
    void deveExecutarCrudDeMaterialComSaldoInicialZero() throws Exception {
        Long id = criarMaterial(" ch-001 ", " Chapa de aco ", "12.50");

        mvc.perform(get("/api/materiais/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value("CH-001"))
                .andExpect(jsonPath("$.nome").value("Chapa de aco"))
                .andExpect(jsonPath("$.quantidadeEstoque").value(0))
                .andExpect(jsonPath("$.status").value("DISPONIVEL"))
                .andExpect(jsonPath("$.estoqueAbaixoMinimo").value(true))
                .andExpect(jsonPath("$.avisos", hasSize(0)))
                .andExpect(jsonPath("$.movimentacoes").doesNotExist());
        mvc.perform(get("/api/materiais"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[*].id", hasItem(id.intValue())));

        mvc.perform(put("/api/materiais/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(atualizacaoMaterial(" ch-001 ", "Chapa revisada",
                                UnidadeMedida.QUILOGRAMA, "0", "15.00"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Chapa revisada"))
                .andExpect(jsonPath("$.quantidadeEstoque").value(0))
                .andExpect(jsonPath("$.estoqueAbaixoMinimo").value(false));
        assertThat(materiais.findById(id).orElseThrow().getNome()).isEqualTo("Chapa revisada");

        mvc.perform(delete("/api/materiais/{id}", id)).andExpect(status().isNoContent())
                .andExpect(content().string(""));
        mvc.perform(get("/api/materiais/{id}", id)).andExpect(status().isNotFound());
    }

    @Test
    void deveExecutarCrudDeFuncionarioPreservandoDataESituacaoNoPut() throws Exception {
        Long id = criarFuncionario(" fun-001 ", "ANA@EXEMPLO.COM");
        mvc.perform(get("/api/funcionarios/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ana@exemplo.com"))
                .andExpect(jsonPath("$.matricula").value("FUN-001"))
                .andExpect(jsonPath("$.dataCadastro").value("2026-11-16"))
                .andExpect(jsonPath("$.ativo").value(true))
                .andExpect(jsonPath("$.movimentacoes").doesNotExist());
        mvc.perform(get("/api/funcionarios")).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(id.intValue())));
        mvc.perform(patch("/api/funcionarios/{id}/status", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ativo\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.ativo").value(false));

        mvc.perform(put("/api/funcionarios/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(new FuncionarioAtualizacaoDto(" Ana atualizada ",
                                "ANA@EXEMPLO.COM", " fun-001 ", " Manutencao ", " Tecnica "))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Ana atualizada"))
                .andExpect(jsonPath("$.setor").value("Manutencao"))
                .andExpect(jsonPath("$.ativo").value(false))
                .andExpect(jsonPath("$.dataCadastro").value("2026-11-16"));
        assertThat(funcionarios.findById(id).orElseThrow().getNome()).isEqualTo("Ana atualizada");

        mvc.perform(patch("/api/funcionarios/{id}/status", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ativo\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.ativo").value(true));
        mvc.perform(delete("/api/funcionarios/{id}", id)).andExpect(status().isNoContent());
        mvc.perform(get("/api/funcionarios/{id}", id)).andExpect(status().isNotFound());
    }

    @Test
    void deveAvisarCustoZeroNasConsultasERetirarAvisoAoCorrigirCusto() throws Exception {
        Long id = criarMaterial("CH-001", "Chapa", "0");
        mvc.perform(get("/api/materiais/{id}", id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.avisos[0]").value("Material com custo unitário zero."));
        mvc.perform(get("/api/materiais")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].avisos[0]").value("Material com custo unitário zero."));
        mvc.perform(get("/api/materiais/busca").param("nome", "chapa")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].avisos[0]").value("Material com custo unitário zero."));
        mvc.perform(put("/api/materiais/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(atualizacaoMaterial("CH-001", "Chapa",
                                UnidadeMedida.QUILOGRAMA, "1", "12.50"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.avisos", hasSize(0)));
    }

    @Test
    void deveBuscarPorTrechoDoNomeIgnorandoCaixaEEspacosNasExtremidades() throws Exception {
        criarMaterial("CH-001", "Chapa de aco", "12.50");
        criarMaterial("TB-001", "Tubo de ACO", "12.50");
        criarMaterial("DS-001", "Disco abrasivo", "12.50");
        mvc.perform(get("/api/materiais/busca").param("nome", "  aCo  "))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get("/api/materiais/busca").param("nome", "inexistente"))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"codigo", "email", "matricula"})
    void deveImpedirDuplicidadeNormalizadaNoCadastro(String campo) throws Exception {
        criarMaterial("CH-001", "Chapa", "12.50");
        criarFuncionario("FUN-001", "ana@exemplo.com");
        String rota = campo.equals("codigo") ? "/api/materiais" : "/api/funcionarios";
        Object entrada = switch (campo) {
            case "codigo" -> criacaoMaterial(" ch-001 ", "Outra chapa", "12.50");
            case "email" -> new FuncionarioCriacaoDto("Bia", "ANA@EXEMPLO.COM", "FUN-002", "Producao", "Tecnica");
            default -> new FuncionarioCriacaoDto("Bia", "bia@exemplo.com", " fun-001 ", "Producao", "Tecnica");
        };
        mvc.perform(post(rota).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(entrada)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.status").value(409));
        assertThat(materiais.count()).isEqualTo(1);
        assertThat(funcionarios.count()).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"codigo", "email", "matricula"})
    void deveImpedirDuplicidadeNaAtualizacaoSemAlterarRegistro(String campo) throws Exception {
        criarMaterial("CH-001", "Chapa", "12.50");
        Long materialId = criarMaterial("TB-001", "Tubo", "12.50");
        criarFuncionario("FUN-001", "ana@exemplo.com");
        Long funcionarioId = criarFuncionario("FUN-002", "bia@exemplo.com");
        String rota = campo.equals("codigo") ? "/api/materiais/" + materialId
                : "/api/funcionarios/" + funcionarioId;
        Object entrada = switch (campo) {
            case "codigo" -> atualizacaoMaterial(" ch-001 ", "Alterado", UnidadeMedida.QUILOGRAMA, "1", "20");
            case "email" -> new FuncionarioAtualizacaoDto("Alterado", "ANA@EXEMPLO.COM", "FUN-002", "Outro", "Outro");
            default -> new FuncionarioAtualizacaoDto("Alterado", "bia@exemplo.com", " fun-001 ", "Outro", "Outro");
        };
        mvc.perform(put(rota).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(entrada)))
                .andExpect(status().isConflict());
        assertThat(materiais.findById(materialId).orElseThrow().getNome()).isEqualTo("Tubo");
        assertThat(funcionarios.findById(funcionarioId).orElseThrow().getNome()).isEqualTo("Ana Silva");
    }

    @ParameterizedTest
    @EnumSource(StatusMovimentacao.class)
    void deveImpedirExclusaoDeBasesComQualquerHistorico(StatusMovimentacao situacao) throws Exception {
        Long materialId = criarMaterial("CH-001", "Chapa", "12.50");
        Long funcionarioId = criarFuncionario("FUN-001", "ana@exemplo.com");
        inserirHistorico(materialId, funcionarioId, situacao);

        mvc.perform(delete("/api/materiais/{id}", materialId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem").value("Não é possível excluir material com histórico de movimentações."));
        mvc.perform(delete("/api/funcionarios/{id}", funcionarioId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem").value("Não é possível excluir funcionário com histórico de movimentações."));
        assertThat(materiais.count()).isEqualTo(1);
        assertThat(funcionarios.count()).isEqualTo(1);
        assertThat(movimentacoes.count()).isEqualTo(1);
    }

    @ParameterizedTest
    @EnumSource(StatusMovimentacao.class)
    void deveImpedirTrocaDeUnidadeDepoisDeQualquerHistorico(StatusMovimentacao situacao) throws Exception {
        Long materialId = criarMaterial("CH-001", "Chapa", "12.50");
        Long funcionarioId = criarFuncionario("FUN-001", "ana@exemplo.com");
        inserirHistorico(materialId, funcionarioId, situacao);

        mvc.perform(put("/api/materiais/{id}", materialId).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(atualizacaoMaterial("CH-001", "Alterado",
                                UnidadeMedida.METRO, "1", "20"))))
                .andExpect(status().isConflict());
        Material material = materiais.findById(materialId).orElseThrow();
        assertThat(material.getUnidadeMedida()).isEqualTo(UnidadeMedida.QUILOGRAMA);
        assertThat(material.getNome()).isEqualTo("Chapa");
    }

    @Test
    void devePermitirTrocaDeUnidadeSemHistoricoEValidarEstoqueMinimoInteiro() throws Exception {
        Long id = criarMaterial("CH-001", "Chapa", "12.50");
        mvc.perform(put("/api/materiais/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(atualizacaoMaterial("CH-001", "Chapa",
                                UnidadeMedida.UNIDADE, "2.000", "12.50"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.unidadeMedida").value("UNIDADE"));
        mvc.perform(put("/api/materiais/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(atualizacaoMaterial("CH-001", "Alterado",
                                UnidadeMedida.UNIDADE, "0.5", "12.50"))))
                .andExpect(status().isBadRequest());
        MaterialCriacaoDto entrada = new MaterialCriacaoDto("PC-001", "Porca", null,
                CategoriaMaterial.COMPONENTE, UnidadeMedida.UNIDADE, new BigDecimal("0.5"), "Galpao B",
                BigDecimal.ONE);
        mvc.perform(post("/api/materiais").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(entrada)))
                .andExpect(status().isBadRequest());
        assertThat(materiais.count()).isEqualTo(1);
        assertThat(materiais.findById(id).orElseThrow().getEstoqueMinimo()).isEqualByComparingTo("2");
    }

    @Test
    void devePreservarSaldoStatusEValoresHistoricosAoAtualizarCadastro() throws Exception {
        Long materialId = criarMaterial("CH-001", "Chapa", "12.50");
        Long funcionarioId = criarFuncionario("FUN-001", "ana@exemplo.com");
        Long movimentacaoId = inserirHistorico(materialId, funcionarioId, StatusMovimentacao.EFETIVADA);

        mvc.perform(patch("/api/materiais/{id}/status", materialId).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"EM_INSPECAO\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.quantidadeEstoque").value(5));
        mvc.perform(put("/api/materiais/{id}", materialId).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(atualizacaoMaterial("CH-001", "Chapa revisada",
                                UnidadeMedida.QUILOGRAMA, "10", "20.00"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.quantidadeEstoque").value(5))
                .andExpect(jsonPath("$.status").value("EM_INSPECAO"));

        Movimentacao historica = movimentacoes.findById(movimentacaoId).orElseThrow();
        assertThat(historica.getValorTotal()).isEqualByComparingTo("62.50");
        assertThat(historica.getSaldoAposMovimentacao()).isEqualByComparingTo("5");
        assertThat(historica.getDataMovimentacao()).isEqualTo(AGORA);
        assertThat(materiais.findById(materialId).orElseThrow().getQuantidadeEstoque()).isEqualByComparingTo("5");
    }

    @ParameterizedTest
    @MethodSource("operacoesInexistentes")
    void deveRetornar404ParaIdInexistente(String metodo, String caminho, String corpo) throws Exception {
        mvc.perform(request(HttpMethod.valueOf(metodo), caminho).contentType(MediaType.APPLICATION_JSON)
                        .content(corpo))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.caminho").value(caminho));
    }

    static Stream<Arguments> operacoesInexistentes() {
        String material = """
                {"codigo":"CH-001","nome":"Chapa","categoria":"MATERIA_PRIMA",
                 "unidadeMedida":"QUILOGRAMA","estoqueMinimo":1,"localizacao":"A","custoUnitario":1}
                """;
        String funcionario = """
                {"nome":"Ana","email":"ana@exemplo.com","matricula":"FUN-001","setor":"A","cargo":"B"}
                """;
        return Stream.of(
                Arguments.of("GET", "/api/materiais/999999", ""),
                Arguments.of("PUT", "/api/materiais/999999", material),
                Arguments.of("PATCH", "/api/materiais/999999/status", "{\"status\":\"INATIVO\"}"),
                Arguments.of("DELETE", "/api/materiais/999999", ""),
                Arguments.of("GET", "/api/funcionarios/999999", ""),
                Arguments.of("PUT", "/api/funcionarios/999999", funcionario),
                Arguments.of("PATCH", "/api/funcionarios/999999/status", "{\"ativo\":false}"),
                Arguments.of("DELETE", "/api/funcionarios/999999", ""));
    }

    @ParameterizedTest
    @MethodSource("requisicoesInvalidas")
    void deveValidarEntradasNasRotasReais(String metodo, String caminho, String corpo) throws Exception {
        mvc.perform(request(HttpMethod.valueOf(metodo), caminho).contentType(MediaType.APPLICATION_JSON)
                        .content(corpo))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
        assertThat(materiais.count()).isZero();
        assertThat(funcionarios.count()).isZero();
    }

    static Stream<Arguments> requisicoesInvalidas() {
        return Stream.of(
                Arguments.of("POST", "/api/materiais", "{}"),
                Arguments.of("POST", "/api/funcionarios", "{\"nome\":\"Ana\",\"email\":\"invalido\"}"),
                Arguments.of("PATCH", "/api/materiais/1/status", "{}"),
                Arguments.of("PATCH", "/api/funcionarios/1/status", "{}"),
                Arguments.of("GET", "/api/materiais/0", ""),
                Arguments.of("GET", "/api/funcionarios/abc", ""));
    }

    @Test
    void deveRejeitarEnvioDeSaldoEDataSemModificarRegistros() throws Exception {
        Long materialId = criarMaterial("CH-001", "Chapa", "12.50");
        Long funcionarioId = criarFuncionario("FUN-001", "ana@exemplo.com");
        String material = json.writeValueAsString(atualizacaoMaterial("CH-001", "Alterado",
                UnidadeMedida.QUILOGRAMA, "1", "20"));
        material = material.substring(0, material.length() - 1) + ",\"quantidadeEstoque\":999}";
        String funcionario = """
                {"nome":"Alterado","email":"ana@exemplo.com","matricula":"FUN-001",
                 "setor":"A","cargo":"B","dataCadastro":"2000-01-01"}
                """;
        mvc.perform(put("/api/materiais/{id}", materialId).contentType(MediaType.APPLICATION_JSON).content(material))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/funcionarios/{id}", funcionarioId).contentType(MediaType.APPLICATION_JSON).content(funcionario))
                .andExpect(status().isBadRequest());
        assertThat(materiais.findById(materialId).orElseThrow().getNome()).isEqualTo("Chapa");
        assertThat(materiais.findById(materialId).orElseThrow().getQuantidadeEstoque()).isEqualByComparingTo("0");
        assertThat(funcionarios.findById(funcionarioId).orElseThrow().getNome()).isEqualTo("Ana Silva");
    }

    private Long criarMaterial(String codigo, String nome, String custo) throws Exception {
        MvcResult resultado = mvc.perform(post("/api/materiais").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(criacaoMaterial(codigo, nome, custo))))
                .andExpect(status().isCreated()).andReturn();
        Long id = json.readTree(resultado.getResponse().getContentAsString()).path("id").asLong();
        assertThat(resultado.getResponse().getHeader("Location")).endsWith("/api/materiais/" + id);
        return id;
    }

    private Long criarFuncionario(String matricula, String email) throws Exception {
        MvcResult resultado = mvc.perform(post("/api/funcionarios").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(new FuncionarioCriacaoDto("Ana Silva", email,
                                matricula, "Producao", "Operadora"))))
                .andExpect(status().isCreated()).andReturn();
        Long id = json.readTree(resultado.getResponse().getContentAsString()).path("id").asLong();
        assertThat(resultado.getResponse().getHeader("Location")).endsWith("/api/funcionarios/" + id);
        return id;
    }

    private MaterialCriacaoDto criacaoMaterial(String codigo, String nome, String custo) {
        return new MaterialCriacaoDto(codigo, nome, null, CategoriaMaterial.MATERIA_PRIMA,
                UnidadeMedida.QUILOGRAMA, new BigDecimal("10.125"), "Galpao A", new BigDecimal(custo));
    }

    private MaterialAtualizacaoDto atualizacaoMaterial(String codigo, String nome,
            UnidadeMedida unidade, String minimo, String custo) {
        return new MaterialAtualizacaoDto(codigo, nome, null, CategoriaMaterial.MATERIA_PRIMA,
                unidade, new BigDecimal(minimo), "Galpao B", new BigDecimal(custo));
    }

    private Long inserirHistorico(Long materialId, Long funcionarioId, StatusMovimentacao situacao) {
        return new TransactionTemplate(gerenciadorTransacoes).execute(estado -> {
            Material material = materiais.findByIdForUpdate(materialId).orElseThrow();
            material.setQuantidadeEstoque(situacao == StatusMovimentacao.EFETIVADA
                    ? new BigDecimal("5") : BigDecimal.ZERO);
            Movimentacao movimentacao = new Movimentacao(material,
                    funcionarios.findById(funcionarioId).orElseThrow(), TipoMovimentacao.ENTRADA,
                    new BigDecimal("5"), AGORA, new BigDecimal("62.50"), new BigDecimal("5"));
            movimentacao.setStatus(situacao);
            if (situacao == StatusMovimentacao.CANCELADA) {
                movimentacao.setDataCancelamento(AGORA.plusSeconds(60));
            }
            return movimentacoes.saveAndFlush(movimentacao).getId();
        });
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class TempoTestes {

        @Bean
        @Primary
        Clock relogioFixo() {
            return Clock.fixed(AGORA, ZoneOffset.UTC);
        }
    }
}
