package br.com.igor.loja_api.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import br.com.igor.loja_api.modelo.StatusVenda;
import br.com.igor.loja_api.modelo.Venda;

// uma linha da lista de vendas: só o essencial.
// os detalhes (itens, pagamentos) continuam no GET /vendas/{id}
public record VendaResumoResponse(
        Long id,
        Long caixaId,
        StatusVenda status,
        LocalDateTime dataHora,
        LocalDateTime dataHoraFinalizacao,
        int quantidadeItens,    // soma das quantidades (2 arroz + 1 camiseta = 3)
        BigDecimal desconto,
        BigDecimal total
) {

    public static VendaResumoResponse de(Venda venda) {
        int quantidade = venda.getItens().stream().mapToInt(item -> item.getQuantidade()).sum();
        return new VendaResumoResponse(
                venda.getId(),
                venda.getCaixa().getId(),
                venda.getStatus(),
                venda.getDataHora(),
                venda.getDataHoraFinalizacao(),
                quantidade,
                venda.getDesconto(),
                venda.getTotal());
    }
}
