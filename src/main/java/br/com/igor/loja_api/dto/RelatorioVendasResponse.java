package br.com.igor.loja_api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

// o relatório inteiro: o período pedido, uma linha por dia e os totais do período
public record RelatorioVendasResponse(
        LocalDate inicio,
        LocalDate fim,
        List<VendasPorDiaResponse> dias,   // só aparecem os dias que tiveram venda
        long quantidadeVendas,
        BigDecimal descontos,
        BigDecimal total
) {
}
