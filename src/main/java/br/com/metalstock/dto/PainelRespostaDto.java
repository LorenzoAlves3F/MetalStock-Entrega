package br.com.metalstock.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record PainelRespostaDto(long materiais, long funcionariosAtivos, long movimentacoesEfetivadas,
        long alertasEstoque, long materiaisEmInspecao, BigDecimal valorEstoque, Instant atualizadoEm) {
}
