package br.com.metalstock.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import br.com.metalstock.dto.FuncionarioCriacaoDto;
import br.com.metalstock.dto.MaterialCriacaoDto;
import br.com.metalstock.dto.MovimentacaoCriacaoDto;
import br.com.metalstock.enums.CategoriaMaterial;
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
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:metalstock-paginacao;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@AutoConfigureMockMvc
class PaginacaoEPortabilidadeTests {

    @Autowired private MockMvc mvc;
    @Autowired private JsonMapper json;
    @Autowired private MaterialService materiais;
    @Autowired private FuncionarioService funcionarios;
    @Autowired private MovimentacaoService movimentacoes;
    @Autowired private MaterialRepository repositorioMateriais;
    @Autowired private FuncionarioRepository repositorioFuncionarios;
    @Autowired private MovimentacaoRepository repositorioMovimentacoes;
    @Autowired private PlatformTransactionManager transacoes;

    private Long materialId;
    private Long funcionarioId;

    @BeforeEach
    @AfterEach
    void limpar() {
        new TransactionTemplate(transacoes).executeWithoutResult(estado -> {
            repositorioMovimentacoes.deleteAllInBatch();
            repositorioMateriais.deleteAllInBatch();
            repositorioFuncionarios.deleteAllInBatch();
        });
    }

    private void prepararDados() {
        for (int i = 0; i < 23; i++) {
            var material = materiais.criar(new MaterialCriacaoDto("PG-" + i, "Material paginacao " + i,
                    null, CategoriaMaterial.MATERIA_PRIMA, UnidadeMedida.UNIDADE, BigDecimal.ZERO,
                    "Galpao A", BigDecimal.ONE));
            var funcionario = funcionarios.criar(new FuncionarioCriacaoDto("Pessoa " + i,
                    "pessoa" + i + "@exemplo.com", "PG-" + i, "Producao", "Operador"));
            if (i == 0) {
                materialId = material.id();
                funcionarioId = funcionario.id();
            }
            movimentacoes.criar(new MovimentacaoCriacaoDto(materialId, funcionarioId,
                    TipoMovimentacao.ENTRADA, BigDecimal.ONE));
        }
    }

    static Stream<Arguments> rotasPaginadas() {
        return Stream.of(
                Arguments.of("/api/materiais"), Arguments.of("/api/funcionarios"),
                Arguments.of("/api/movimentacoes"), Arguments.of("/api/materiais/busca?nome=paginacao"),
                Arguments.of("/api/materiais/{id}/movimentacoes"),
                Arguments.of("/api/funcionarios/{id}/movimentacoes"));
    }

    @ParameterizedTest
    @MethodSource("rotasPaginadas")
    void devePaginarNoBancoSemOmitirOuRepetirRegistros(String modelo) throws Exception {
        prepararDados();
        String rota = rota(modelo);
        List<Long> ids = new ArrayList<>();
        for (int pagina = 0; pagina < 4; pagina++) {
            var resposta = mvc.perform(get(rota).param("pagina", Integer.toString(pagina)).param("tamanho", "7"))
                    .andExpect(status().isOk())
                    .andExpect(header().string("X-Pagina", Integer.toString(pagina)))
                    .andExpect(header().string("X-Tamanho", "7"))
                    .andExpect(header().string("X-Total-Registros", "23"))
                    .andExpect(header().string("X-Total-Paginas", "4"))
                    .andExpect(jsonPath("$.length()").value(pagina == 3 ? 2 : 7)).andReturn();
            json.readTree(resposta.getResponse().getContentAsString()).forEach(item -> ids.add(item.get("id").asLong()));
        }
        assertThat(ids).hasSize(23).doesNotHaveDuplicates().isSorted();
        mvc.perform(get(rota).param("pagina", "4").param("tamanho", "7"))
                .andExpect(status().isOk()).andExpect(content().json("[]"))
                .andExpect(header().string("X-Total-Registros", "23"));
        mvc.perform(get(rota)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(20))
                .andExpect(header().string("X-Pagina", "0"))
                .andExpect(header().string("X-Tamanho", "20"));
    }

    @ParameterizedTest
    @MethodSource("rotasPaginadas")
    void deveValidarParametrosAntesDeExecutarConsulta(String modelo) throws Exception {
        materialId = 1L;
        funcionarioId = 1L;
        String rota = rota(modelo);
        for (String[] parametro : List.of(new String[]{"pagina", "-1"}, new String[]{"tamanho", "0"},
                new String[]{"tamanho", "101"}, new String[]{"pagina", "texto"},
                new String[]{"tamanho", "1.5"}, new String[]{"pagina", "2147483648"})) {
            mvc.perform(get(rota).param(parametro[0], parametro[1]))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
        }
    }

    @Test
    void deveUsarOPrefixoDaRequisicaoNoLocationENosErros() throws Exception {
        String corpo = json.writeValueAsString(new MaterialCriacaoDto("PREFIXO", "Material prefixo",
                null, CategoriaMaterial.MATERIA_PRIMA, UnidadeMedida.UNIDADE,
                BigDecimal.ZERO, "Galpao", BigDecimal.ONE));
        var resposta = mvc.perform(post("/metalstock/api/materiais").contextPath("/metalstock")
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isCreated()).andReturn();
        String localizacao = resposta.getResponse().getHeader("Location");
        assertThat(localizacao).startsWith("http://localhost/metalstock/api/materiais/");
        mvc.perform(get(java.net.URI.create(localizacao).getPath()).contextPath("/metalstock"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.codigo").value("PREFIXO"));
        mvc.perform(get("/metalstock/api/materiais/0").contextPath("/metalstock"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.caminho").value("/metalstock/api/materiais/0"));
    }

    private String rota(String modelo) {
        return modelo.replace("{id}", (modelo.contains("funcionarios") ? funcionarioId : materialId).toString());
    }
}
