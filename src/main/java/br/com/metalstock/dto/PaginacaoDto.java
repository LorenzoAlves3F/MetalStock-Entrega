package br.com.metalstock.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public record PaginacaoDto(
        @Min(value = 0, message = "A página deve ser maior ou igual a zero.")
        @Schema(defaultValue = "0", description = "Índice da página, começando em zero")
        Integer pagina,

        @Min(value = 1, message = "O tamanho da página deve ser de pelo menos 1.")
        @Max(value = 100, message = "O tamanho da página deve ser de no máximo 100.")
        @Schema(defaultValue = "20", description = "Registros por página, de 1 a 100")
        Integer tamanho
) {
    public PaginacaoDto {
        pagina = pagina == null ? 0 : pagina;
        tamanho = tamanho == null ? 20 : tamanho;
    }

    public Pageable paraConsulta() {
        return PageRequest.of(pagina, tamanho, Sort.by("id"));
    }
}
