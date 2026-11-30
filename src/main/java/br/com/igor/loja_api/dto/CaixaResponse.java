package br.com.igor.loja_api.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import br.com.igor.loja_api.modelo.Caixa;
import br.com.igor.loja_api.modelo.StatusCaixa;
import br.com.igor.loja_api.modelo.TipoMovimentacao;

// como um turno de caixa aparece no JSON de resposta
public record CaixaResponse(
        Long id,
        int numero,
        String operador,
        StatusCaixa status,
        BigDecimal valorAbertura,
        LocalDateTime dataHoraAbertura,
        LocalDateTime dataHoraFechamento,
        List<MovimentacaoResponse> movimentacoes,
        BigDecimal totalSuprimentos,
        BigDecimal totalSangrias,
        BigDecimal dinheiroDasVendas,
        BigDecimal dinheiroEmGaveta,
        BigDecimal valorContado,
        BigDecimal diferenca
) {

    // dinheiroDasVendas vem do service (o Caixa não conhece as vendas)
    public static CaixaResponse de(Caixa caixa, BigDecimal dinheiroDasVendas) {
        List<MovimentacaoResponse> movimentacoes = caixa.getMovimentacoes().stream()
                .map(MovimentacaoResponse::de)
                .toList();
        return new CaixaResponse(
                caixa.getId(),
                caixa.getNumero(),
                caixa.getOperador(),
                caixa.getStatus(),
                caixa.getValorAbertura(),
                caixa.getDataHoraAbertura(),
                caixa.getDataHoraFechamento(),
                movimentacoes,
                caixa.getTotal(TipoMovimentacao.SUPRIMENTO),
                caixa.getTotal(TipoMovimentacao.SANGRIA),
                dinheiroDasVendas,
                caixa.dinheiroEmGaveta(dinheiroDasVendas),
                caixa.getValorContado(),
                caixa.getDiferenca());
    }
}
