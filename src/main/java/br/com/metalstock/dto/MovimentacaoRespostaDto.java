package br.com.metalstock.dto;

import java.math.BigDecimal;
import java.time.Instant;

import br.com.metalstock.enums.StatusMovimentacao;
import br.com.metalstock.enums.TipoMovimentacao;

public record MovimentacaoRespostaDto(
        Long id,
        Long materialId,
        Long funcionarioId,
        TipoMovimentacao tipo,
        BigDecimal quantidade,
        Instant dataMovimentacao,
        StatusMovimentacao status,
        BigDecimal valorTotal,
        BigDecimal saldoAposMovimentacao,
        Instant dataCancelamento
) {
}
