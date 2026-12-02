package br.com.metalstock.dto;

import java.time.Instant;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

public record ErroResposta(
        Instant timestamp,
        int status,
        String erro,
        String mensagem,
        String caminho,
        @JsonInclude(JsonInclude.Include.NON_EMPTY) List<CampoErro> campos
) {
    public ErroResposta {
        campos = List.copyOf(campos);
    }
}
