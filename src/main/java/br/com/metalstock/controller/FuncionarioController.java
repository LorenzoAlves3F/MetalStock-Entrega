package br.com.metalstock.controller;

import java.util.List;

import br.com.metalstock.dto.FuncionarioAtualizacaoDto;
import br.com.metalstock.dto.FuncionarioCriacaoDto;
import br.com.metalstock.dto.FuncionarioRespostaDto;
import br.com.metalstock.dto.FuncionarioStatusDto;
import br.com.metalstock.dto.PaginacaoDto;
import br.com.metalstock.service.FuncionarioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/funcionarios")
@Tag(name = "Funcionários", description = "Cadastro dos responsáveis pelas movimentações")
public class FuncionarioController {

    private final FuncionarioService servico;

    public FuncionarioController(FuncionarioService servico) {
        this.servico = servico;
    }

    @PostMapping
    @Operation(summary = "Cadastrar funcionário", description = "E-mail e matrícula únicos. Data de cadastro gerada pelo servidor; funcionário nasce ativo.")
    @ApiResponse(responseCode = "201", description = "Funcionário criado; Location contém a URL de consulta")
    public ResponseEntity<FuncionarioRespostaDto> criar(@Valid @RequestBody FuncionarioCriacaoDto entrada) {
        FuncionarioRespostaDto resposta = servico.criar(entrada);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(resposta.id()).toUri()).body(resposta);
    }

    @GetMapping
    @Operation(summary = "Listar funcionários")
    public ResponseEntity<List<FuncionarioRespostaDto>> listar(@Valid @ModelAttribute @ParameterObject PaginacaoDto paginacao) {
        return RespostaPaginada.de(servico.listar(paginacao));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar funcionário por ID")
    public ResponseEntity<FuncionarioRespostaDto> buscarPorId(@PathVariable @Positive Long id) {
        return ResponseEntity.ok(servico.buscarPorId(id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Atualizar cadastro do funcionário", description = "Preserva data de cadastro e situação de ativo.")
    public ResponseEntity<FuncionarioRespostaDto> atualizar(@PathVariable @Positive Long id,
            @Valid @RequestBody FuncionarioAtualizacaoDto entrada) {
        return ResponseEntity.ok(servico.atualizar(id, entrada));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Ativar ou inativar funcionário")
    public ResponseEntity<FuncionarioRespostaDto> alterarStatus(@PathVariable @Positive Long id,
            @Valid @RequestBody FuncionarioStatusDto entrada) {
        return ResponseEntity.ok(servico.alterarStatus(id, entrada));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Excluir funcionário sem histórico", description = "Qualquer histórico, inclusive cancelado, impede exclusão (409).")
    @ApiResponse(responseCode = "204", description = "Funcionário excluído; resposta sem corpo")
    public ResponseEntity<Void> excluir(@PathVariable @Positive Long id) {
        servico.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
