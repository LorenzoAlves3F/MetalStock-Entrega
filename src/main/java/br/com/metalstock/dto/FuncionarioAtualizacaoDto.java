package br.com.metalstock.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record FuncionarioAtualizacaoDto(
        @NotBlank(message = "O nome é obrigatório.")
        @Size(max = 150, message = "O nome deve ter no máximo 150 caracteres.")
        String nome,

        @NotBlank(message = "O e-mail é obrigatório.")
        @Email(message = "Informe um e-mail válido.")
        @Size(max = 254, message = "O e-mail deve ter no máximo 254 caracteres.")
        String email,

        @NotBlank(message = "A matrícula é obrigatória.")
        @Size(max = 50, message = "A matrícula deve ter no máximo 50 caracteres.")
        String matricula,

        @NotBlank(message = "O setor é obrigatório.")
        @Size(max = 100, message = "O setor deve ter no máximo 100 caracteres.")
        String setor,

        @NotBlank(message = "O cargo é obrigatório.")
        @Size(max = 100, message = "O cargo deve ter no máximo 100 caracteres.")
        String cargo
) {
}
