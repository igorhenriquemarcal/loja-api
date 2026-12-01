package br.com.igor.loja_api.dto;

import java.time.LocalDateTime;

import br.com.igor.loja_api.modelo.MovimentacaoEstoque;
import br.com.igor.loja_api.modelo.TipoMovimentacaoEstoque;

// uma linha do histórico do estoque, do jeito que aparece no JSON
public record MovimentacaoEstoqueResponse(
        Long id,
        int produtoCodigo,
        String produtoNome,
        TipoMovimentacaoEstoque tipo,
        int quantidade,
        int estoqueAnterior,
        int estoqueNovo,
        String motivo,
        Long vendaId,
        LocalDateTime dataHora
) {

    public static MovimentacaoEstoqueResponse de(MovimentacaoEstoque m) {
        return new MovimentacaoEstoqueResponse(
                m.getId(),
                m.getProduto().getCodigo(),
                m.getProduto().getNome(),
                m.getTipo(),
                m.getQuantidade(),
                m.getEstoqueAnterior(),
                m.getEstoqueNovo(),
                m.getMotivo(),
                m.getVendaId(),
                m.getDataHora());
    }
}
