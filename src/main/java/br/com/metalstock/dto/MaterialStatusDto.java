package br.com.metalstock.dto;

import br.com.metalstock.enums.StatusMaterial;
import jakarta.validation.constraints.NotNull;

public record MaterialStatusDto(
        @NotNull(message = "O status do material é obrigatório.")
        StatusMaterial status
) {
}
