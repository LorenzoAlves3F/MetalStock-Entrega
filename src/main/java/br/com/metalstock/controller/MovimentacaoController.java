package br.com.metalstock.controller;

import java.util.List;

import br.com.metalstock.dto.MovimentacaoCriacaoDto;
import br.com.metalstock.dto.MovimentacaoRespostaDto;
import br.com.metalstock.dto.PaginacaoDto;
import br.com.metalstock.service.MovimentacaoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api")
@Tag(name = "Movimentações", description = "Entradas, saídas e histórico de estoque")
public class MovimentacaoController {

    private final MovimentacaoService servico;

    public MovimentacaoController(MovimentacaoService servico) {
        this.servico = servico;
    }

    @PostMapping("/movimentacoes")
    @ApiResponse(responseCode = "201", description = "Movimentação efetivada; Location contém a URL de consulta")
    @Operation(summary = "Registrar movimentação", description = "Recebe IDs, tipo e quantidade. Calcula data, valor e saldo no servidor. Conflitos de estoque, limite ou situação retornam 409.")
    public ResponseEntity<MovimentacaoRespostaDto> criar(@Valid @RequestBody MovimentacaoCriacaoDto entrada) {
        MovimentacaoRespostaDto resposta = servico.criar(entrada);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(resposta.id()).toUri()).body(resposta);
    }

    @GetMapping("/movimentacoes")
    @Operation(summary = "Listar movimentações", description = "Inclui efetivadas e canceladas, em ordem de ID.")
    public ResponseEntity<List<MovimentacaoRespostaDto>> listar(@Valid @ModelAttribute @ParameterObject PaginacaoDto paginacao) {
        return RespostaPaginada.de(servico.listar(paginacao));
    }

    @GetMapping("/movimentacoes/{id}")
    @Operation(summary = "Consultar movimentação por ID")
    public ResponseEntity<MovimentacaoRespostaDto> buscarPorId(@PathVariable @Positive Long id) {
        return ResponseEntity.ok(servico.buscarPorId(id));
    }

    @GetMapping("/materiais/{id}/movimentacoes")
    @Operation(summary = "Consultar histórico do material", description = "Retorna 404 se a base não existe; lista vazia se existe sem histórico.")
    public ResponseEntity<List<MovimentacaoRespostaDto>> listarPorMaterial(@PathVariable @Positive Long id,
            @Valid @ModelAttribute @ParameterObject PaginacaoDto paginacao) {
        return RespostaPaginada.de(servico.listarPorMaterial(id, paginacao));
    }

    @GetMapping("/funcionarios/{id}/movimentacoes")
    @Operation(summary = "Consultar histórico do funcionário", description = "Inclui movimentações canceladas.")
    public ResponseEntity<List<MovimentacaoRespostaDto>> listarPorFuncionario(@PathVariable @Positive Long id,
            @Valid @ModelAttribute @ParameterObject PaginacaoDto paginacao) {
        return RespostaPaginada.de(servico.listarPorFuncionario(id, paginacao));
    }

    @PatchMapping("/movimentacoes/{id}/cancelamento")
    @Operation(summary = "Cancelar movimentação", description = "Corpo vazio. Estorna uma única vez, preservando valores históricos. Cancelamento repetido ou estorno sem saldo retorna 409.")
    public ResponseEntity<MovimentacaoRespostaDto> cancelar(@PathVariable @Positive Long id) {
        return ResponseEntity.ok(servico.cancelar(id));
    }
}
