package br.com.igor.loja_api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import br.com.igor.loja_api.repositorio.VendasPorDiaLinha;

// um dia do relatório de vendas
public record VendasPorDiaResponse(
        LocalDate dia,
        long quantidadeVendas,
        BigDecimal subtotal,    // soma dos itens
        BigDecimal descontos,
        BigDecimal total        // subtotal - descontos = o que entrou de fato
) {

    public static VendasPorDiaResponse de(VendasPorDiaLinha linha) {
        return new VendasPorDiaResponse(
                linha.getDia(),
                linha.getQuantidade(),
                linha.getSubtotal(),
                linha.getDescontos(),
                linha.getSubtotal().subtract(linha.getDescontos()));
    }
}
