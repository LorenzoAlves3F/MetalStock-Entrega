package br.com.metalstock.dto;

import java.math.BigDecimal;

import br.com.metalstock.enums.TipoMovimentacao;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record MovimentacaoCriacaoDto(
        @NotNull(message = "O material é obrigatório.")
        @Positive(message = "O identificador do material deve ser positivo.")
        Long materialId,

        @NotNull(message = "O funcionário é obrigatório.")
        @Positive(message = "O identificador do funcionário deve ser positivo.")
        Long funcionarioId,

        @NotNull(message = "O tipo de movimentação é obrigatório.")
        TipoMovimentacao tipo,

        @NotNull(message = "A quantidade é obrigatória.")
        @DecimalMin(value = "0", inclusive = false, message = "A quantidade deve ser maior que zero.")
        @Digits(integer = 16, fraction = 3,
                message = "A quantidade deve ter até 16 dígitos inteiros e 3 casas decimais.")
        BigDecimal quantidade
) {
}
