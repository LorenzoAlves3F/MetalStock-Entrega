package br.com.metalstock.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import br.com.metalstock.dto.FuncionarioCriacaoDto;
import br.com.metalstock.dto.MaterialCriacaoDto;
import br.com.metalstock.dto.MovimentacaoCriacaoDto;
import br.com.metalstock.enums.CategoriaMaterial;
import br.com.metalstock.enums.StatusMaterial;
import br.com.metalstock.enums.StatusMovimentacao;
import br.com.metalstock.enums.TipoMovimentacao;
import br.com.metalstock.enums.UnidadeMedida;
import br.com.metalstock.repository.FuncionarioRepository;
import br.com.metalstock.repository.MaterialRepository;
import br.com.metalstock.repository.MovimentacaoRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:metalstock-movimentacoes;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@AutoConfigureMockMvc
@Import(MovimentacoesTests.TempoTestes.class)
class MovimentacoesTests {

    private static final Instant AGORA = Instant.parse("2026-12-01T13:00:00Z");

    @Autowired private MockMvc mvc;
    @Autowired private JsonMapper json;
    @Autowired private MaterialRepository materiais;
    @Autowired private FuncionarioRepository funcionarios;
    @Autowired private MovimentacaoRepository movimentacoes;
    @Autowired private PlatformTransactionManager transacoes;

    private Long materialId;
    private Long funcionarioId;

    @BeforeEach
    void preparar() throws Exception {
        limpar();
        materialId = criarMaterial("MAT-TESTE", UnidadeMedida.QUILOGRAMA, "12.50");
        funcionarioId = criarFuncionario("FUN-TESTE");
    }

    @AfterEach
    void limpar() {
        new TransactionTemplate(transacoes).executeWithoutResult(estado -> {
            movimentacoes.deleteAllInBatch();
            materiais.deleteAllInBatch();
            funcionarios.deleteAllInBatch();
        });
    }

    @Test
    void deveExecutarFluxoCompletoComHistoricoFiltradoESnapshots() throws Exception {
        Long entrada = registrar(TipoMovimentacao.ENTRADA, "100");
        Long saida = registrar(TipoMovimentacao.SAIDA, "10");
        verificarSaldo("90");
        mvc.perform(get("/api/movimentacoes/{id}", entrada)).andExpect(status().isOk())
                .andExpect(jsonPath("$.dataMovimentacao").value(AGORA.toString()))
                .andExpect(jsonPath("$.valorTotal").value(1250))
                .andExpect(jsonPath("$.saldoAposMovimentacao").value(100))
                .andExpect(jsonPath("$.materialId").value(materialId))
                .andExpect(jsonPath("$.funcionarioId").value(funcionarioId))
                .andExpect(jsonPath("$.material").doesNotExist())
                .andExpect(jsonPath("$.funcionario").doesNotExist());

        Long outroMaterial = criarMaterial("OUTRO", UnidadeMedida.METRO, "1");
        Long outroFuncionario = criarFuncionario("OUTRO");
        enviar(new MovimentacaoCriacaoDto(outroMaterial, outroFuncionario, TipoMovimentacao.ENTRADA,
                BigDecimal.ONE)).andExpect(status().isCreated());
        mvc.perform(get("/api/movimentacoes")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));
        for (String caminho : List.of("/api/materiais/" + materialId + "/movimentacoes",
                "/api/funcionarios/" + funcionarioId + "/movimentacoes")) {
            mvc.perform(get(caminho)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(2))
                    .andExpect(jsonPath("$[0].id").value(entrada))
                    .andExpect(jsonPath("$[1].id").value(saida));
        }
        cancelar(saida).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELADA"))
                .andExpect(jsonPath("$.dataCancelamento").value(AGORA.toString()))
                .andExpect(jsonPath("$.saldoAposMovimentacao").value(90));
        verificarSaldo("100");
        mvc.perform(get("/api/materiais/{id}/movimentacoes", materialId))
                .andExpect(jsonPath("$[1].status").value("CANCELADA"));
        cancelar(saida).andExpect(status().isConflict());
        verificarSaldo("100");
        mvc.perform(delete("/api/materiais/{id}", materialId)).andExpect(status().isConflict());
        mvc.perform(delete("/api/funcionarios/{id}", funcionarioId)).andExpect(status().isConflict());
    }

    @ParameterizedTest
    @EnumSource(TipoMovimentacao.class)
    void deveAplicarSinalCorretoEEstornarCadaTipo(TipoMovimentacao tipo) throws Exception {
        registrar(TipoMovimentacao.ENTRADA, "20");
        Long id = registrar(tipo, "3.125");
        verificarSaldo(eSaida(tipo) ? "16.875" : "23.125");
        cancelar(id).andExpect(status().isOk());
        verificarSaldo("20");
        assertThat(movimentacoes.findById(id).orElseThrow().getStatus()).isEqualTo(StatusMovimentacao.CANCELADA);
    }

    @ParameterizedTest
    @EnumSource(value = TipoMovimentacao.class, names = {"SAIDA", "AJUSTE_SAIDA"})
    void deveRejeitarSaldoInsuficienteSemPersistirNada(TipoMovimentacao tipo) throws Exception {
        registrar(TipoMovimentacao.ENTRADA, "5");
        enviar(entrada(tipo, "5.001")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem").value("Estoque insuficiente para realizar a operação."));
        verificarSaldo("5");
        assertThat(movimentacoes.count()).isEqualTo(1);
    }

    @Test
    void devePermitirLimiteExatoRecusarExcessoEIsentarAjuste() throws Exception {
        registrar(TipoMovimentacao.ENTRADA, "2000");
        registrar(TipoMovimentacao.SAIDA, "400");
        enviar(entrada(TipoMovimentacao.SAIDA, "400.001")).andExpect(status().isConflict());
        verificarSaldo("1600");
        registrar(TipoMovimentacao.AJUSTE_SAIDA, "500");
        verificarSaldo("1100");
        assertThat(movimentacoes.count()).isEqualTo(3);
    }

    @Test
    void deveCalcularValorComArredondamentoMonetario() throws Exception {
        Long id = registrar(TipoMovimentacao.ENTRADA, "0.001");
        assertThat(movimentacoes.findById(id).orElseThrow().getValorTotal()).isEqualByComparingTo("0.01");
        Long segundo = registrar(TipoMovimentacao.ENTRADA, "0.002");
        assertThat(movimentacoes.findById(segundo).orElseThrow().getValorTotal()).isEqualByComparingTo("0.03");
    }

    @ParameterizedTest
    @MethodSource("situacoesETipos")
    void deveRespeitarMatrizDeDisponibilidade(StatusMaterial situacao, TipoMovimentacao tipo) throws Exception {
        registrar(TipoMovimentacao.ENTRADA, "20");
        alterarSituacao(situacao);
        boolean permitido = situacao == StatusMaterial.DISPONIVEL
                || (situacao == StatusMaterial.EM_INSPECAO && !eSaida(tipo));
        enviar(entrada(tipo, "2")).andExpect(permitido ? status().isCreated() : status().isConflict());
        verificarSaldo(permitido ? (eSaida(tipo) ? "18" : "22") : "20");
        assertThat(movimentacoes.count()).isEqualTo(permitido ? 2 : 1);
        assertThat(materiais.findById(materialId).orElseThrow().getStatus()).isEqualTo(situacao);
    }

    static Stream<Arguments> situacoesETipos() {
        return Stream.of(StatusMaterial.values()).flatMap(situacao ->
                Stream.of(TipoMovimentacao.values()).map(tipo -> Arguments.of(situacao, tipo)));
    }

    @ParameterizedTest
    @EnumSource(TipoMovimentacao.class)
    void deveRecusarFuncionarioInativo(TipoMovimentacao tipo) throws Exception {
        registrar(TipoMovimentacao.ENTRADA, "20");
        mvc.perform(patch("/api/funcionarios/{id}/status", funcionarioId)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"ativo\":false}"))
                .andExpect(status().isOk());
        enviar(entrada(tipo, "2")).andExpect(status().isConflict());
        verificarSaldo("20");
        assertThat(movimentacoes.count()).isEqualTo(1);
    }

    @ParameterizedTest
    @EnumSource(UnidadeMedida.class)
    void deveValidarFracaoConformeUnidade(UnidadeMedida unidade) throws Exception {
        materialId = criarMaterial("UN-" + unidade, unidade, "1");
        enviar(entrada(TipoMovimentacao.ENTRADA, "1.125"))
                .andExpect(unidade == UnidadeMedida.UNIDADE ? status().isBadRequest() : status().isCreated());
        verificarSaldo(unidade == UnidadeMedida.UNIDADE ? "0" : "1.125");
        registrar(TipoMovimentacao.ENTRADA, "2.000");
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "0.0001", "10000000000000000"})
    void deveRecusarQuantidadeInvalida(String quantidade) throws Exception {
        enviar(entrada(TipoMovimentacao.ENTRADA, quantidade)).andExpect(status().isBadRequest());
        verificarSaldo("0");
        assertThat(movimentacoes.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"dataMovimentacao", "valorTotal", "saldoAposMovimentacao", "status", "dataCancelamento"})
    void deveRecusarCamposCalculadosNaRotaReal(String campo) throws Exception {
        String corpo = json.writeValueAsString(entrada(TipoMovimentacao.ENTRADA, "1"));
        mvc.perform(post("/api/movimentacoes").contentType(MediaType.APPLICATION_JSON)
                        .content(corpo.substring(0, corpo.length() - 1) + ",\"" + campo + "\":0}"))
                .andExpect(status().isBadRequest());
        verificarSaldo("0");
    }

    @Test
    void deveValidarReferenciasEIdsNasRotasReais() throws Exception {
        enviar(new MovimentacaoCriacaoDto(Long.MAX_VALUE, funcionarioId, TipoMovimentacao.ENTRADA, BigDecimal.ONE))
                .andExpect(status().isNotFound());
        enviar(new MovimentacaoCriacaoDto(materialId, Long.MAX_VALUE, TipoMovimentacao.ENTRADA, BigDecimal.ONE))
                .andExpect(status().isNotFound());
        enviar(new MovimentacaoCriacaoDto(null, funcionarioId, TipoMovimentacao.ENTRADA, BigDecimal.ONE))
                .andExpect(status().isBadRequest());
        enviar(new MovimentacaoCriacaoDto(materialId, 0L, TipoMovimentacao.ENTRADA, BigDecimal.ONE))
                .andExpect(status().isBadRequest());
        for (String rota : List.of("/api/movimentacoes/", "/api/materiais/", "/api/funcionarios/")) {
            String sufixo = rota.equals("/api/movimentacoes/") ? "" : "/movimentacoes";
            mvc.perform(get(rota + Long.MAX_VALUE + sufixo)).andExpect(status().isNotFound());
            mvc.perform(get(rota + "0" + sufixo)).andExpect(status().isBadRequest());
        }
        cancelar(Long.MAX_VALUE).andExpect(status().isNotFound());
        cancelar(-1L).andExpect(status().isBadRequest());
        verificarSaldo("0");
        assertThat(movimentacoes.count()).isZero();
    }

    @Test
    void deveDistinguirHistoricoVazioDeBaseInexistente() throws Exception {
        mvc.perform(get("/api/movimentacoes")).andExpect(content().json("[]"));
        mvc.perform(get("/api/materiais/{id}/movimentacoes", materialId)).andExpect(content().json("[]"));
        mvc.perform(get("/api/funcionarios/{id}/movimentacoes", funcionarioId)).andExpect(content().json("[]"));
    }

    @Test
    void deveBloquearEstornoSemSaldoSemMudarStatusNemData() throws Exception {
        Long entradaId = registrar(TipoMovimentacao.ENTRADA, "10");
        registrar(TipoMovimentacao.SAIDA, "8");
        cancelar(entradaId).andExpect(status().isConflict());
        verificarSaldo("2");
        var encontrada = movimentacoes.findById(entradaId).orElseThrow();
        assertThat(encontrada.getStatus()).isEqualTo(StatusMovimentacao.EFETIVADA);
        assertThat(encontrada.getDataCancelamento()).isNull();
        assertThat(encontrada.getSaldoAposMovimentacao()).isEqualByComparingTo("10");
    }

    @ParameterizedTest
    @EnumSource(StatusMaterial.class)
    void devePermitirCancelamentoMesmoComBasesInativas(StatusMaterial situacao) throws Exception {
        registrar(TipoMovimentacao.ENTRADA, "10");
        Long id = registrar(TipoMovimentacao.SAIDA, "4");
        alterarSituacao(situacao);
        mvc.perform(patch("/api/funcionarios/{id}/status", funcionarioId)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"ativo\":false}"))
                .andExpect(status().isOk());
        cancelar(id).andExpect(status().isOk());
        verificarSaldo("10");
        assertThat(materiais.findById(materialId).orElseThrow().getStatus()).isEqualTo(situacao);
    }

    @Test
    void devePreservarValorHistoricoDepoisDeAlterarCusto() throws Exception {
        Long id = registrar(TipoMovimentacao.ENTRADA, "10");
        String atualizacao = json.writeValueAsString(new MaterialCriacaoDto("MAT-TESTE", "Material revisado",
                null, CategoriaMaterial.MATERIA_PRIMA, UnidadeMedida.QUILOGRAMA,
                new BigDecimal("100"), "Galpao A", new BigDecimal("20")));
        mvc.perform(put("/api/materiais/{id}", materialId).contentType(MediaType.APPLICATION_JSON)
                        .content(atualizacao)).andExpect(status().isOk());
        Long nova = registrar(TipoMovimentacao.ENTRADA, "1");
        cancelar(id).andExpect(status().isOk()).andExpect(jsonPath("$.valorTotal").value(125))
                .andExpect(jsonPath("$.saldoAposMovimentacao").value(10));
        assertThat(movimentacoes.findById(nova).orElseThrow().getValorTotal()).isEqualByComparingTo("20");
        verificarSaldo("1");
        mvc.perform(get("/api/materiais/{id}", materialId)).andExpect(jsonPath("$.estoqueAbaixoMinimo").value(true));
    }

    @Test
    void devePermitirCustoZeroSemDesativarAsOutrasRegras() throws Exception {
        materialId = criarMaterial("GRATUITO", UnidadeMedida.UNIDADE, "0");
        registrar(TipoMovimentacao.ENTRADA, "10000");
        Long id = registrar(TipoMovimentacao.SAIDA, "6000");
        assertThat(movimentacoes.findById(id).orElseThrow().getValorTotal()).isEqualByComparingTo("0");
        enviar(entrada(TipoMovimentacao.SAIDA, "5000")).andExpect(status().isConflict());
        verificarSaldo("4000");
    }

    @Test
    void deveRecusarOverflowDoValorSemAlterarBanco() throws Exception {
        materialId = criarMaterial("VALOR-MAXIMO", UnidadeMedida.UNIDADE, "99999999999999999.99");
        enviar(entrada(TipoMovimentacao.ENTRADA, "2")).andExpect(status().isBadRequest());
        verificarSaldo("0");
        assertThat(movimentacoes.count()).isZero();
    }

    @Test
    void deveRecusarOverflowDoSaldoSemAlterarBanco() throws Exception {
        materialId = criarMaterial("SALDO-MAXIMO", UnidadeMedida.QUILOGRAMA, "0");
        registrar(TipoMovimentacao.ENTRADA, "9999999999999999.999");
        enviar(entrada(TipoMovimentacao.ENTRADA, "0.001")).andExpect(status().isBadRequest());
        verificarSaldo("9999999999999999.999");
        assertThat(movimentacoes.count()).isEqualTo(1);
    }

    @Test
    void deveRecusarOverflowDoEstornoSemCancelar() throws Exception {
        materialId = criarMaterial("ESTORNO-MAXIMO", UnidadeMedida.QUILOGRAMA, "0");
        registrar(TipoMovimentacao.ENTRADA, "9999999999999999.999");
        Long id = registrar(TipoMovimentacao.SAIDA, "1");
        registrar(TipoMovimentacao.ENTRADA, "1");
        cancelar(id).andExpect(status().isBadRequest());
        verificarSaldo("9999999999999999.999");
        assertThat(movimentacoes.findById(id).orElseThrow().getStatus()).isEqualTo(StatusMovimentacao.EFETIVADA);
    }

    @Test
    void devePreservarHistoricoCanceladoERecusarEdicaoOuExclusao() throws Exception {
        Long id = registrar(TipoMovimentacao.ENTRADA, "1");
        cancelar(id).andExpect(status().isOk());
        mvc.perform(delete("/api/materiais/{id}", materialId)).andExpect(status().isConflict());
        mvc.perform(delete("/api/funcionarios/{id}", funcionarioId)).andExpect(status().isConflict());
        mvc.perform(delete("/api/movimentacoes/{id}", id)).andExpect(status().isMethodNotAllowed());
        mvc.perform(put("/api/movimentacoes/{id}", id).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isMethodNotAllowed());
        assertThat(movimentacoes.count()).isEqualTo(1);
    }

    @Test
    @Timeout(30)
    void duasSaidasConcorrentesNaoPodemConsumirOMesmoSaldo() throws Exception {
        registrar(TipoMovimentacao.ENTRADA, "10");

        Long outroFuncionario = criarFuncionario("CONCORRENTE");
        var outraEntrada = new MovimentacaoCriacaoDto(materialId, outroFuncionario,
                TipoMovimentacao.SAIDA, new BigDecimal("7"));
        List<Integer> respostas = simultaneas(
                () -> enviar(entrada(TipoMovimentacao.SAIDA, "7")).andReturn().getResponse().getStatus(),
                () -> enviar(outraEntrada).andReturn().getResponse().getStatus());
        assertThat(respostas).containsExactlyInAnyOrder(201, 409);
        verificarSaldo("3");
        assertThat(movimentacoes.count()).isEqualTo(2);
    }

    @Test
    @Timeout(30)
    void doisCancelamentosConcorrentesDevemEstornarUmaUnicaVez() throws Exception {
        registrar(TipoMovimentacao.ENTRADA, "10");
        Long id = registrar(TipoMovimentacao.SAIDA, "4");
        List<Integer> respostas = simultaneas(
                () -> cancelar(id).andReturn().getResponse().getStatus(),
                () -> cancelar(id).andReturn().getResponse().getStatus());
        assertThat(respostas).containsExactlyInAnyOrder(200, 409);
        verificarSaldo("10");
        assertThat(movimentacoes.count()).isEqualTo(2);
    }

    @Test
    @Timeout(30)
    void saidaECancelamentoDeEntradaConcorrentesDevemPreservarSaldo() throws Exception {
        Long id = registrar(TipoMovimentacao.ENTRADA, "10");
        List<Integer> respostas = simultaneas(
                () -> enviar(entrada(TipoMovimentacao.SAIDA, "7")).andReturn().getResponse().getStatus(),
                () -> cancelar(id).andReturn().getResponse().getStatus());
        if (respostas.get(0) == 201) {
            assertThat(respostas.get(1)).isEqualTo(409);
            verificarSaldo("3");
            assertThat(movimentacoes.count()).isEqualTo(2);
        } else {
            assertThat(respostas).containsExactly(409, 200);
            verificarSaldo("0");
            assertThat(movimentacoes.count()).isEqualTo(1);
        }
    }

    private List<Integer> simultaneas(Callable<Integer> primeira, Callable<Integer> segunda) throws Exception {
        CountDownLatch prontas = new CountDownLatch(2);
        CountDownLatch largada = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var a = executor.submit(() -> { prontas.countDown(); largada.await(10, TimeUnit.SECONDS); return primeira.call(); });
            var b = executor.submit(() -> { prontas.countDown(); largada.await(10, TimeUnit.SECONDS); return segunda.call(); });
            assertThat(prontas.await(10, TimeUnit.SECONDS)).isTrue();
            largada.countDown();
            return List.of(a.get(15, TimeUnit.SECONDS), b.get(15, TimeUnit.SECONDS));
        }
    }

    private Long criarMaterial(String codigo, UnidadeMedida unidade, String custo) throws Exception {
        var dto = new MaterialCriacaoDto(codigo, "Material de teste", null, CategoriaMaterial.MATERIA_PRIMA,
                unidade, BigDecimal.TEN, "Galpao A", new BigDecimal(custo));
        return id(mvc.perform(post("/api/materiais").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(dto))).andExpect(status().isCreated()).andReturn());
    }

    private Long criarFuncionario(String matricula) throws Exception {
        var dto = new FuncionarioCriacaoDto("Ana Teste", matricula + "@exemplo.com", matricula, "Producao", "Operadora");
        return id(mvc.perform(post("/api/funcionarios").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(dto))).andExpect(status().isCreated()).andReturn());
    }

    private MovimentacaoCriacaoDto entrada(TipoMovimentacao tipo, String quantidade) {
        return new MovimentacaoCriacaoDto(materialId, funcionarioId, tipo, new BigDecimal(quantidade));
    }

    private org.springframework.test.web.servlet.ResultActions enviar(MovimentacaoCriacaoDto entrada) throws Exception {
        return mvc.perform(post("/api/movimentacoes").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(entrada)));
    }

    private Long registrar(TipoMovimentacao tipo, String quantidade) throws Exception {
        MvcResult resultado = enviar(entrada(tipo, quantidade)).andExpect(status().isCreated()).andReturn();
        Long id = id(resultado);
        assertThat(resultado.getResponse().getHeader("Location")).endsWith("/api/movimentacoes/" + id);
        return id;
    }

    private org.springframework.test.web.servlet.ResultActions cancelar(Long id) throws Exception {
        return mvc.perform(patch("/api/movimentacoes/{id}/cancelamento", id));
    }

    private void alterarSituacao(StatusMaterial situacao) throws Exception {
        mvc.perform(patch("/api/materiais/{id}/status", materialId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"" + situacao + "\"}")).andExpect(status().isOk());
    }

    private Long id(MvcResult resultado) throws Exception {
        return json.readTree(resultado.getResponse().getContentAsString()).get("id").asLong();
    }

    private void verificarSaldo(String esperado) {
        assertThat(materiais.findById(materialId).orElseThrow().getQuantidadeEstoque()).isEqualByComparingTo(esperado);
    }

    private boolean eSaida(TipoMovimentacao tipo) {
        return tipo == TipoMovimentacao.SAIDA || tipo == TipoMovimentacao.AJUSTE_SAIDA;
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
