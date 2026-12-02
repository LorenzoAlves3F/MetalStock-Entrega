package br.com.metalstock.dto;

import java.math.BigDecimal;

import br.com.metalstock.enums.StatusMaterial;
import br.com.metalstock.enums.UnidadeMedida;

public record AlertaEstoqueDto(Long materialId, String codigo, String nome,
        BigDecimal quantidadeEstoque, BigDecimal estoqueMinimo, BigDecimal quantidadeReposicao,
        UnidadeMedida unidadeMedida, String localizacao, StatusMaterial status, String nivel) {
}
