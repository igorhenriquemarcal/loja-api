package br.com.igor.loja_api.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

// a "ficha" que chega no POST /caixas
// ex.: { "numero": 1, "valorAbertura": 100.00 }
// o OPERADOR não vem mais aqui: é quem está logado (assim ninguém abre caixa no nome de outra pessoa)
public record AbrirCaixaRequest(

        @Positive(message = "O número do caixa deve ser maior que zero.")
        int numero,

        // pode ser zero (caixa que começa sem troco), mas não negativo
        @NotNull(message = "O valor de abertura é obrigatório.")
        @PositiveOrZero(message = "O valor de abertura não pode ser negativo.")
        @Digits(integer = 8, fraction = 2, message = "O valor deve ter no máximo 2 casas decimais.")
        BigDecimal valorAbertura
) {
}
