package br.com.metalstock.controller;

import java.util.List;

import br.com.metalstock.dto.MaterialAtualizacaoDto;
import br.com.metalstock.dto.MaterialCriacaoDto;
import br.com.metalstock.dto.MaterialRespostaDto;
import br.com.metalstock.dto.MaterialStatusDto;
import br.com.metalstock.dto.PaginacaoDto;
import br.com.metalstock.service.MaterialService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/materiais")
@Tag(name = "Materiais", description = "Cadastro e disponibilidade dos materiais")
public class MaterialController {

    private final MaterialService servico;

    public MaterialController(MaterialService servico) {
        this.servico = servico;
    }

    @PostMapping
    @Operation(summary = "Cadastrar material", description = "Saldo inicial zero e status DISPONIVEL. Código único; saldo e status não são aceitos no cadastro.")
    @ApiResponse(responseCode = "201", description = "Material criado; Location contém a URL de consulta")
    public ResponseEntity<MaterialRespostaDto> criar(@Valid @RequestBody MaterialCriacaoDto entrada) {
        MaterialRespostaDto resposta = servico.criar(entrada);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(resposta.id()).toUri()).body(resposta);
    }

    @GetMapping
    @Operation(summary = "Listar materiais")
    public ResponseEntity<List<MaterialRespostaDto>> listar(@Valid @ModelAttribute @ParameterObject PaginacaoDto paginacao) {
        return RespostaPaginada.de(servico.listar(paginacao));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar material por ID")
    public ResponseEntity<MaterialRespostaDto> buscarPorId(@PathVariable @Positive Long id) {
        return ResponseEntity.ok(servico.buscarPorId(id));
    }

    @GetMapping("/busca")
    @Operation(summary = "Buscar material por trecho do nome", description = "Ignora maiúsculas e minúsculas. Nome deve ser informado.")
    public ResponseEntity<List<MaterialRespostaDto>> buscarPorNome(
            @RequestParam @NotBlank(message = "O nome para busca é obrigatório.") String nome,
            @Valid @ModelAttribute @ParameterObject PaginacaoDto paginacao) {
        return RespostaPaginada.de(servico.buscarPorNome(nome, paginacao));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Atualizar cadastro do material", description = "Preserva saldo e status. Unidade não pode mudar após existir histórico.")
    public ResponseEntity<MaterialRespostaDto> atualizar(@PathVariable @Positive Long id,
            @Valid @RequestBody MaterialAtualizacaoDto entrada) {
        return ResponseEntity.ok(servico.atualizar(id, entrada));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Alterar disponibilidade do material", description = "DISPONIVEL, EM_INSPECAO ou INATIVO. Não altera o saldo.")
    public ResponseEntity<MaterialRespostaDto> alterarStatus(@PathVariable @Positive Long id,
            @Valid @RequestBody MaterialStatusDto entrada) {
        return ResponseEntity.ok(servico.alterarStatus(id, entrada));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Excluir material sem histórico", description = "Qualquer histórico, inclusive cancelado, impede exclusão (409).")
    @ApiResponse(responseCode = "204", description = "Material excluído; resposta sem corpo")
    public ResponseEntity<Void> excluir(@PathVariable @Positive Long id) {
        servico.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
