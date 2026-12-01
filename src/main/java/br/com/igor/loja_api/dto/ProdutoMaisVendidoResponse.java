package br.com.igor.loja_api.dto;

import java.math.BigDecimal;

// uma linha do ranking de produtos mais vendidos.
// a própria consulta JPQL cria este record com "SELECT new ...ProdutoMaisVendidoResponse(...)"
public record ProdutoMaisVendidoResponse(
        int codigo,
        String nome,
        Long quantidadeVendida,     // SUM de inteiros vem como Long
        BigDecimal valorVendido     // soma de quantidade x preço da época (antes do desconto da venda)
) {
}
