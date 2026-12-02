package br.com.metalstock.dto;

import java.math.BigDecimal;
import java.util.List;

import br.com.metalstock.enums.CategoriaMaterial;
import br.com.metalstock.enums.StatusMaterial;
import br.com.metalstock.enums.UnidadeMedida;

public record MaterialRespostaDto(
        Long id,
        String codigo,
        String nome,
        String descricao,
        CategoriaMaterial categoria,
        UnidadeMedida unidadeMedida,
        BigDecimal quantidadeEstoque,
        BigDecimal estoqueMinimo,
        String localizacao,
        BigDecimal custoUnitario,
        StatusMaterial status,
        boolean estoqueAbaixoMinimo,
        List<String> avisos
) {
    public MaterialRespostaDto {
        avisos = List.copyOf(avisos);
    }
}
