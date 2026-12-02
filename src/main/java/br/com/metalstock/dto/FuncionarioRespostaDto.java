package br.com.metalstock.dto;

import java.time.LocalDate;

public record FuncionarioRespostaDto(
        Long id,
        String nome,
        String email,
        String matricula,
        String setor,
        String cargo,
        LocalDate dataCadastro,
        boolean ativo
) {
}
