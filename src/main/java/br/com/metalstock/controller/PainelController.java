package br.com.metalstock.controller;

import java.util.List;

import br.com.metalstock.dto.AlertaEstoqueDto;
import br.com.metalstock.dto.PaginacaoDto;
import br.com.metalstock.dto.PainelRespostaDto;
import br.com.metalstock.service.PainelService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@Tag(name = "Painel e alertas")
public class PainelController {

    private final PainelService servico;

    public PainelController(PainelService servico) {
        this.servico = servico;
    }

    @GetMapping("/painel")
    @Operation(summary = "Consultar indicadores do estoque")
    public ResponseEntity<PainelRespostaDto> resumo() {
        return ResponseEntity.ok(servico.resumo());
    }

    @GetMapping("/alertas/estoque")
    @Operation(summary = "Consultar alertas de estoque", description = "Materiais não inativos abaixo do mínimo, priorizando menores saldos. Recalculados a cada consulta.")
    public ResponseEntity<List<AlertaEstoqueDto>> alertas(@Valid @ModelAttribute @ParameterObject PaginacaoDto paginacao) {
        return RespostaPaginada.de(servico.alertas(paginacao));
    }
}
