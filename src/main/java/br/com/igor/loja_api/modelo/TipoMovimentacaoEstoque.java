package br.com.igor.loja_api.modelo;

// por que o estoque de um produto mudou
public enum TipoMovimentacaoEstoque {
    ENTRADA,         // chegou mercadoria do fornecedor (+)
    AJUSTE,          // inventário: contaram a prateleira e corrigiram (+ ou -)
    VENDA,           // saiu numa venda finalizada (-)
    ESTORNO_VENDA    // voltou porque a venda finalizada foi cancelada (+)
}
