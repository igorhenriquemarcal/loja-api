package br.com.igor.loja_api.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

import br.com.igor.loja_api.modelo.FormaPagamento;
import br.com.igor.loja_api.modelo.StatusCaixa;

// o "relatório de fechamento" do turno: quanto vendeu, em que forma, e se a gaveta bateu
public record ResumoCaixaResponse(
        Long caixaId,
        int numero,
        String operador,
        StatusCaixa status,
        LocalDateTime dataHoraAbertura,
        LocalDateTime dataHoraFechamento,

        // vendas
        long quantidadeVendas,           // finalizadas
        long quantidadeCanceladas,
        BigDecimal totalVendido,         // soma das vendas finalizadas (já com desconto)
        BigDecimal totalDescontos,       // quanto foi dado de desconto no turno
        Map<FormaPagamento, BigDecimal> totalPorForma,   // DINHEIRO já sem o troco

        // gaveta (só dinheiro em espécie)
        BigDecimal valorAbertura,
        BigDecimal totalSuprimentos,
        BigDecimal totalSangrias,
        BigDecimal dinheiroEsperado,     // o que o sistema calcula que deveria ter
        BigDecimal valorContado,         // o que o operador contou (null se ainda aberto)
        BigDecimal diferenca             // contado - esperado (null se ainda aberto)
) {
}
