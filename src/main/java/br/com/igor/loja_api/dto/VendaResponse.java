package br.com.igor.loja_api.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import br.com.igor.loja_api.modelo.StatusVenda;
import br.com.igor.loja_api.modelo.Venda;

// como a venda aparece no JSON de resposta.
// por que não devolver a entidade Venda direto? Venda tem itens, e cada item aponta de volta
// para a Venda... o JSON ficaria em loop infinito. O DTO corta isso e mostra só o necessário.
public record VendaResponse(
        Long id,
        Long caixaId,
        LocalDateTime dataHora,
        LocalDateTime dataHoraFinalizacao,
        LocalDateTime dataHoraCancelamento,
        StatusVenda status,
        List<ItemVendaResponse> itens,
        BigDecimal subtotal,     // soma dos itens
        BigDecimal desconto,     // em R$
        BigDecimal total,        // subtotal - desconto = o que o cliente paga
        List<PagamentoResponse> pagamentos,
        BigDecimal totalPago,
        BigDecimal faltaPagar,
        BigDecimal troco
) {

    public static VendaResponse de(Venda venda) {
        List<ItemVendaResponse> itens = venda.getItens().stream()
                .map(ItemVendaResponse::de)
                .toList();
        List<PagamentoResponse> pagamentos = venda.getPagamentos().stream()
                .map(PagamentoResponse::de)
                .toList();
        return new VendaResponse(
                venda.getId(),
                venda.getCaixa().getId(),
                venda.getDataHora(),
                venda.getDataHoraFinalizacao(),
                venda.getDataHoraCancelamento(),
                venda.getStatus(),
                itens,
                venda.getSubtotal(),
                venda.getDesconto(),
                venda.getTotal(),
                pagamentos,
                venda.getTotalPago(),
                venda.getFaltaPagar(),
                venda.getTroco());
    }
}
