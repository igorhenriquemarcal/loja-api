package br.com.igor.loja_api.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import br.com.igor.loja_api.modelo.Caixa;
import br.com.igor.loja_api.modelo.StatusCaixa;

// como um turno de caixa aparece no JSON de resposta
public record CaixaResponse(
        Long id,
        int numero,
        String operador,
        StatusCaixa status,
        BigDecimal valorAbertura,
        LocalDateTime dataHoraAbertura,
        LocalDateTime dataHoraFechamento
) {

    public static CaixaResponse de(Caixa caixa) {
        return new CaixaResponse(
                caixa.getId(),
                caixa.getNumero(),
                caixa.getOperador(),
                caixa.getStatus(),
                caixa.getValorAbertura(),
                caixa.getDataHoraAbertura(),
                caixa.getDataHoraFechamento());
    }
}
