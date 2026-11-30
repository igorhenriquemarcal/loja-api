package br.com.igor.loja_api.dto;

import jakarta.validation.constraints.NotNull;

// a "ficha" que chega no POST /vendas: em qual turno de caixa a venda está sendo feita
// ex.: { "caixaId": 1 }
public record AbrirVendaRequest(

        @NotNull(message = "O caixaId é obrigatório.")
        Long caixaId
) {
}
