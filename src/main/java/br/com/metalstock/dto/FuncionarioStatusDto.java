package br.com.metalstock.dto;

import jakarta.validation.constraints.NotNull;

public record FuncionarioStatusDto(
        @NotNull(message = "A situação do funcionário é obrigatória.")
        Boolean ativo
) {
}
