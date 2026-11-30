package br.com.igor.loja_api.dto;

import java.math.BigDecimal;

import br.com.igor.loja_api.modelo.FormaPagamento;
import br.com.igor.loja_api.modelo.Pagamento;

// como um pagamento aparece no JSON de resposta
public record PagamentoResponse(
        Long id,
        FormaPagamento forma,
        BigDecimal valor
) {

    public static PagamentoResponse de(Pagamento pagamento) {
        return new PagamentoResponse(pagamento.getId(), pagamento.getForma(), pagamento.getValor());
    }
}
