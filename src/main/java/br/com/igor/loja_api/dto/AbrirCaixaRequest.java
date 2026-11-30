package br.com.igor.loja_api.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

// a "ficha" que chega no POST /caixas
// ex.: { "numero": 1, "operador": "Ana", "valorAbertura": 100.00 }
public record AbrirCaixaRequest(

        @Positive(message = "O número do caixa deve ser maior que zero.")
        int numero,

        @NotBlank(message = "O operador é obrigatório.")
        @Size(max = 60, message = "O nome do operador pode ter no máximo 60 caracteres.")
        String operador,

        // pode ser zero (caixa que começa sem troco), mas não negativo
        @NotNull(message = "O valor de abertura é obrigatório.")
        @PositiveOrZero(message = "O valor de abertura não pode ser negativo.")
        @Digits(integer = 8, fraction = 2, message = "O valor deve ter no máximo 2 casas decimais.")
        BigDecimal valorAbertura
) {
}
