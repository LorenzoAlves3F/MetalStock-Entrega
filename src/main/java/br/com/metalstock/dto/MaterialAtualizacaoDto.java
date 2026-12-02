package br.com.metalstock.dto;

import java.math.BigDecimal;

import br.com.metalstock.enums.CategoriaMaterial;
import br.com.metalstock.enums.UnidadeMedida;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record MaterialAtualizacaoDto(
        @NotBlank(message = "O código é obrigatório.")
        @Size(max = 50, message = "O código deve ter no máximo 50 caracteres.")
        String codigo,

        @NotBlank(message = "O nome é obrigatório.")
        @Size(max = 150, message = "O nome deve ter no máximo 150 caracteres.")
        String nome,

        @Size(max = 1000, message = "A descrição deve ter no máximo 1000 caracteres.")
        String descricao,

        @NotNull(message = "A categoria é obrigatória.")
        CategoriaMaterial categoria,

        @NotNull(message = "A unidade de medida é obrigatória.")
        UnidadeMedida unidadeMedida,

        @NotNull(message = "O estoque mínimo é obrigatório.")
        @DecimalMin(value = "0", message = "O estoque mínimo não pode ser negativo.")
        @Digits(integer = 16, fraction = 3,
                message = "O estoque mínimo deve ter até 16 dígitos inteiros e 3 casas decimais.")
        BigDecimal estoqueMinimo,

        @NotBlank(message = "A localização é obrigatória.")
        @Size(max = 150, message = "A localização deve ter no máximo 150 caracteres.")
        String localizacao,

        @NotNull(message = "O custo unitário é obrigatório.")
        @DecimalMin(value = "0", message = "O custo unitário não pode ser negativo.")
        @Digits(integer = 17, fraction = 2,
                message = "O custo unitário deve ter até 17 dígitos inteiros e 2 casas decimais.")
        BigDecimal custoUnitario
) {
}
