package br.com.igor.loja_api.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import br.com.igor.loja_api.modelo.MovimentacaoCaixa;
import br.com.igor.loja_api.modelo.TipoMovimentacao;

public record MovimentacaoResponse(
        Long id,
        TipoMovimentacao tipo,
        BigDecimal valor,
        String motivo,
        LocalDateTime dataHora
) {

    public static MovimentacaoResponse de(MovimentacaoCaixa movimentacao) {
        return new MovimentacaoResponse(
                movimentacao.getId(),
                movimentacao.getTipo(),
                movimentacao.getValor(),
                movimentacao.getMotivo(),
                movimentacao.getDataHora());
    }
}
