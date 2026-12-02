package br.com.metalstock.dto;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;

import br.com.metalstock.enums.CategoriaMaterial;
import br.com.metalstock.enums.StatusMaterial;
import br.com.metalstock.enums.StatusMovimentacao;
import br.com.metalstock.enums.TipoMovimentacao;
import br.com.metalstock.enums.UnidadeMedida;
import br.com.metalstock.exception.ConflitoException;
import br.com.metalstock.exception.DadosInvalidosException;
import br.com.metalstock.exception.RecursoNaoEncontradoException;
import br.com.metalstock.exception.RegraNegocioException;
import br.com.metalstock.exception.TratadorGlobalErros;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.Validator;
import jakarta.validation.constraints.Positive;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(controllers = ContratosHttpTests.ControladorTeste.class)
@Import({TratadorGlobalErros.class, ContratosHttpTests.ControladorTeste.class})
class ContratosHttpTests {

    private static final String MATERIAL = """
            {"codigo":"CH-001","nome":"Chapa de aco","descricao":null,
             "categoria":"MATERIA_PRIMA","unidadeMedida":"QUILOGRAMA",
             "estoqueMinimo":10.125,"localizacao":"Galpao A","custoUnitario":12.50}
            """;

    private static final String FUNCIONARIO = """
            {"nome":"Ana Silva","email":"ana@exemplo.com","matricula":"FUN-001",
             "setor":"Producao","cargo":"Operadora"}
            """;

    private static final String MOVIMENTACAO = """
            {"materialId":1,"funcionarioId":2,"tipo":"ENTRADA","quantidade":125.375}
            """;

    @Autowired
    private MockMvc mvc;

    @ParameterizedTest
    @MethodSource("requisicoesValidas")
    void deveAceitarDtosValidosInclusiveCustoZeroEInativacao(String metodo, String caminho,
                                                          String json) throws Exception {
        mvc.perform(request(HttpMethod.valueOf(metodo), caminho)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isNoContent());
    }

    static Stream<Arguments> requisicoesValidas() {
        return Stream.of(
                Arguments.of("POST", "/teste/materiais", MATERIAL.replace("12.50", "0")),
                Arguments.of("PUT", "/teste/materiais/1", MATERIAL),
                Arguments.of("POST", "/teste/funcionarios", FUNCIONARIO),
                Arguments.of("PUT", "/teste/funcionarios/1", FUNCIONARIO),
                Arguments.of("PATCH", "/teste/materiais/1/status", "{\"status\":\"EM_INSPECAO\"}"),
                Arguments.of("PATCH", "/teste/funcionarios/1/status", "{\"ativo\":false}"),
                Arguments.of("POST", "/teste/movimentacoes", MOVIMENTACAO));
    }

    @ParameterizedTest
    @MethodSource("requisicoesInvalidas")
    void deveRetornarErrosDeCampoParaDtosInvalidos(String metodo, String caminho,
                                                 String json, String campo) throws Exception {
        mvc.perform(request(HttpMethod.valueOf(metodo), caminho)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.erro").value("Requisição inválida"))
                .andExpect(jsonPath("$.timestamp", endsWith("Z")))
                .andExpect(jsonPath("$.caminho").value(caminho))
                .andExpect(jsonPath("$.campos[*].campo", hasItem(campo)))
                .andExpect(jsonPath("$.campos[0].mensagem").isNotEmpty())
                .andExpect(jsonPath("$.campos[0].valorRejeitado").doesNotExist());
    }

    static Stream<Arguments> requisicoesInvalidas() {
        return Stream.of(
                Arguments.of("POST", "/teste/materiais", MATERIAL.replace("CH-001", "   "), "codigo"),
                Arguments.of("PUT", "/teste/materiais/1", MATERIAL.replace("Chapa de aco", "a".repeat(151)), "nome"),
                Arguments.of("POST", "/teste/materiais", MATERIAL.replace("12.50", "-0.01"), "custoUnitario"),
                Arguments.of("POST", "/teste/materiais", MATERIAL.replace("12.50", "12.501"), "custoUnitario"),
                Arguments.of("POST", "/teste/materiais", MATERIAL.replace("10.125", "10.1251"), "estoqueMinimo"),
                Arguments.of("POST", "/teste/materiais", MATERIAL.replace("10.125", "10000000000000000"), "estoqueMinimo"),
                Arguments.of("POST", "/teste/funcionarios", FUNCIONARIO.replace("ana@exemplo.com", "email-invalido"), "email"),
                Arguments.of("PUT", "/teste/funcionarios/1", FUNCIONARIO.replace("FUN-001", ""), "matricula"),
                Arguments.of("PATCH", "/teste/materiais/1/status", "{}", "status"),
                Arguments.of("PATCH", "/teste/funcionarios/1/status", "{}", "ativo"),
                Arguments.of("POST", "/teste/movimentacoes", MOVIMENTACAO.replace("125.375", "0"), "quantidade"),
                Arguments.of("POST", "/teste/movimentacoes", MOVIMENTACAO.replace("125.375", "1.0001"), "quantidade"),
                Arguments.of("POST", "/teste/movimentacoes", MOVIMENTACAO.replace("\"materialId\":1", "\"materialId\":0"), "materialId"));
    }

    @ParameterizedTest
    @MethodSource("camposProtegidos")
    void deveRejeitarCamposControladosPeloBackend(String metodo, String caminho, String json,
                                                String campo, String valor) throws Exception {
        String tentativa = json.strip().substring(0, json.strip().length() - 1)
                + ",\"" + campo + "\":" + valor + "}";

        mvc.perform(request(HttpMethod.valueOf(metodo), caminho)
                        .contentType(MediaType.APPLICATION_JSON).content(tentativa))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("JSON inválido: confira os campos, tipos e valores informados."));
    }

    static Stream<Arguments> camposProtegidos() {
        return Stream.of(
                Arguments.of("POST", "/teste/materiais", MATERIAL, "quantidadeEstoque", "100"),
                Arguments.of("PUT", "/teste/materiais/1", MATERIAL, "quantidadeEstoque", "100"),
                Arguments.of("POST", "/teste/materiais", MATERIAL, "status", "\"INATIVO\""),
                Arguments.of("POST", "/teste/funcionarios", FUNCIONARIO, "dataCadastro", "\"2020-01-01\""),
                Arguments.of("PUT", "/teste/funcionarios/1", FUNCIONARIO, "ativo", "false"),
                Arguments.of("POST", "/teste/movimentacoes", MOVIMENTACAO, "dataMovimentacao", "\"2020-01-01T00:00:00Z\""),
                Arguments.of("POST", "/teste/movimentacoes", MOVIMENTACAO, "valorTotal", "0"),
                Arguments.of("POST", "/teste/movimentacoes", MOVIMENTACAO, "saldoAposMovimentacao", "999"),
                Arguments.of("POST", "/teste/movimentacoes", MOVIMENTACAO, "status", "\"CANCELADA\""));
    }

    @ParameterizedTest
    @MethodSource("jsonsInvalidos")
    void deveRejeitarJsonInvalidoSemExporDetalhesDeConversao(String json) throws Exception {
        mvc.perform(post("/teste/movimentacoes").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.campos").doesNotExist())
                .andExpect(content().string(not(containsString("Exception"))))
                .andExpect(content().string(not(containsString("br.com.metalstock"))));
    }

    static Stream<Arguments> jsonsInvalidos() {
        return Stream.of(
                Arguments.of("{"),
                Arguments.of(MOVIMENTACAO.replace("ENTRADA", "INVALIDA")),
                Arguments.of(MOVIMENTACAO.replace("\"ENTRADA\"", "0")),
                Arguments.of(MOVIMENTACAO.replace("\"materialId\":1", "\"materialId\":1.9")));
    }

    @ParameterizedTest
    @MethodSource("falhasEsperadas")
    void devePadronizarFalhasDeDominioEPersistencia(String tipo, int codigo, String mensagem) throws Exception {
        mvc.perform(get("/teste/falhas/" + tipo).queryParam("detalhe", "nao-deve-aparecer"))
                .andExpect(status().is(codigo))
                .andExpect(jsonPath("$.status").value(codigo))
                .andExpect(jsonPath("$.mensagem").value(mensagem))
                .andExpect(jsonPath("$.timestamp", endsWith("Z")))
                .andExpect(jsonPath("$.caminho").value("/teste/falhas/" + tipo))
                .andExpect(jsonPath("$.campos").doesNotExist())
                .andExpect(jsonPath("$.trace").doesNotExist())
                .andExpect(jsonPath("$.exception").doesNotExist())
                .andExpect(content().string(not(containsString("PRIVADO"))))
                .andExpect(content().string(not(containsString("nao-deve-aparecer"))));
    }

    static Stream<Arguments> falhasEsperadas() {
        return Stream.of(
                Arguments.of("inexistente", 404, "Material não encontrado."),
                Arguments.of("conflito", 409, "Código de material já cadastrado."),
                Arguments.of("regra", 409, "Saldo insuficiente."),
                Arguments.of("dados", 400, "A quantidade para UNIDADE deve ser inteira."),
                Arguments.of("integridade", 409, "A operação viola a unicidade ou os vínculos dos dados."),
                Arguments.of("concorrencia", 409, "O registro está sendo alterado. Tente novamente."),
                Arguments.of("inesperada", 500, "Não foi possível concluir a operação. Tente novamente mais tarde."));
    }

    @Test
    void devePadronizarConstraintViolationException() throws Exception {
        mvc.perform(get("/teste/falhas/validacao"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[0].campo").value("ativo"))
                .andExpect(jsonPath("$.campos[0].mensagem").value("A situação do funcionário é obrigatória."));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/teste/identificadores/abc", "/teste/limites?limite=0"})
    void devePadronizarErrosDeParametros(String caminho) throws Exception {
        mvc.perform(get(caminho))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.mensagem").isNotEmpty());
    }

    @Test
    void devePadronizarRotaInexistente() throws Exception {
        mvc.perform(get("/rota-inexistente"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.caminho").value("/rota-inexistente"));
    }

    @Test
    void devePreservarCodigoECabecalhoDeMetodoNaoPermitido() throws Exception {
        mvc.perform(post("/teste/respostas/material"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string("Allow", containsString("GET")))
                .andExpect(jsonPath("$.status").value(405));
    }

    @Test
    void devePreservarTipoDeConteudoNaoSuportado() throws Exception {
        mvc.perform(post("/teste/materiais").contentType(MediaType.TEXT_PLAIN).content(MATERIAL))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.status").value(415));
    }

    @Test
    void deveSerializarMaterialComAvisoSemColecaoDeEntidades() throws Exception {
        mvc.perform(get("/teste/respostas/material"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.custoUnitario").value(0))
                .andExpect(jsonPath("$.estoqueAbaixoMinimo").value(true))
                .andExpect(jsonPath("$.avisos[0]").value("Material com custo unitário zero."))
                .andExpect(jsonPath("$.movimentacoes").doesNotExist());
    }

    @Test
    void deveSerializarFuncionarioSemHistoricoAninhado() throws Exception {
        mvc.perform(get("/teste/respostas/funcionario"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dataCadastro").value("2026-11-03"))
                .andExpect(jsonPath("$.ativo").value(true))
                .andExpect(jsonPath("$.movimentacoes").doesNotExist());
    }

    @Test
    void deveSerializarMovimentacaoComIdsEDatasUtc() throws Exception {
        mvc.perform(get("/teste/respostas/movimentacao"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.materialId").value(1))
                .andExpect(jsonPath("$.funcionarioId").value(2))
                .andExpect(jsonPath("$.dataMovimentacao").value("2026-11-03T20:00:00Z"))
                .andExpect(jsonPath("$.status").value("EFETIVADA"))
                .andExpect(jsonPath("$.dataCancelamento").isEmpty())
                .andExpect(jsonPath("$.material").doesNotExist())
                .andExpect(jsonPath("$.funcionario").doesNotExist());
    }

    @TestComponent
    @RestController
    @RequestMapping("/teste")
    public static class ControladorTeste {

        private final Validator validador;

        public ControladorTeste(Validator validador) {
            this.validador = validador;
        }

        @PostMapping("/materiais")
        public ResponseEntity<Void> criarMaterial(@Valid @RequestBody MaterialCriacaoDto entrada) {
            return ResponseEntity.noContent().build();
        }

        @PutMapping("/materiais/{id}")
        public ResponseEntity<Void> atualizarMaterial(@Valid @RequestBody MaterialAtualizacaoDto entrada) {
            return ResponseEntity.noContent().build();
        }

        @PostMapping("/funcionarios")
        public ResponseEntity<Void> criarFuncionario(@Valid @RequestBody FuncionarioCriacaoDto entrada) {
            return ResponseEntity.noContent().build();
        }

        @PutMapping("/funcionarios/{id}")
        public ResponseEntity<Void> atualizarFuncionario(@Valid @RequestBody FuncionarioAtualizacaoDto entrada) {
            return ResponseEntity.noContent().build();
        }

        @PatchMapping("/materiais/{id}/status")
        public ResponseEntity<Void> alterarStatusMaterial(@Valid @RequestBody MaterialStatusDto entrada) {
            return ResponseEntity.noContent().build();
        }

        @PatchMapping("/funcionarios/{id}/status")
        public ResponseEntity<Void> alterarStatusFuncionario(@Valid @RequestBody FuncionarioStatusDto entrada) {
            return ResponseEntity.noContent().build();
        }

        @PostMapping("/movimentacoes")
        public ResponseEntity<Void> criarMovimentacao(@Valid @RequestBody MovimentacaoCriacaoDto entrada) {
            return ResponseEntity.noContent().build();
        }

        @GetMapping("/identificadores/{id}")
        public Long consultarIdentificador(@PathVariable Long id) {
            return id;
        }

        @GetMapping("/limites")
        public int consultarLimite(@RequestParam @Positive int limite) {
            return limite;
        }

        @GetMapping("/falhas/{tipo}")
        public void provocarFalha(@PathVariable String tipo) {
            throw switch (tipo) {
                case "inexistente" -> new RecursoNaoEncontradoException("Material não encontrado.");
                case "conflito" -> new ConflitoException("Código de material já cadastrado.");
                case "regra" -> new RegraNegocioException("Saldo insuficiente.");
                case "dados" -> new DadosInvalidosException("A quantidade para UNIDADE deve ser inteira.");
                case "integridade" -> new DataIntegrityViolationException("SQL_PRIVADO");
                case "concorrencia" -> new CannotAcquireLockException("LOCK_PRIVADO");
                case "validacao" -> new ConstraintViolationException(
                        validador.validate(new FuncionarioStatusDto(null)));
                default -> new IllegalStateException("DETALHE_PRIVADO");
            };
        }

        @GetMapping("/respostas/{recurso}")
        public Object consultarResposta(@PathVariable String recurso) {
            return switch (recurso) {
                case "material" -> new MaterialRespostaDto(1L, "CH-001", "Chapa", null,
                        CategoriaMaterial.MATERIA_PRIMA, UnidadeMedida.QUILOGRAMA,
                        BigDecimal.ZERO, new BigDecimal("10"), "Galpao A", BigDecimal.ZERO,
                        StatusMaterial.DISPONIVEL, true, List.of("Material com custo unitário zero."));
                case "funcionario" -> new FuncionarioRespostaDto(2L, "Ana Silva", "ana@exemplo.com",
                        "FUN-001", "Producao", "Operadora", LocalDate.of(2026, 11, 3), true);
                case "movimentacao" -> new MovimentacaoRespostaDto(3L, 1L, 2L, TipoMovimentacao.ENTRADA,
                        new BigDecimal("125.375"), Instant.parse("2026-11-03T20:00:00Z"),
                        StatusMovimentacao.EFETIVADA, new BigDecimal("1567.19"),
                        new BigDecimal("125.375"), null);
                default -> throw new RecursoNaoEncontradoException("Recurso de teste não encontrado.");
            };
        }
    }
}
