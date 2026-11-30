package br.com.igor.loja_api.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

// a "ficha" de sangria ou suprimento
// ex.: { "valor": 500.00, "motivo": "Depósito no cofre" }
public record MovimentacaoRequest(

        @NotNull(message = "O valor é obrigatório.")
        @Positive(message = "O valor deve ser maior que zero.")
        @Digits(integer = 8, fraction = 2, message = "O valor deve ter no máximo 2 casas decimais.")
        BigDecimal valor,

        // dinheiro saindo/entrando da gaveta sempre precisa de uma explicação
        @NotBlank(message = "O motivo é obrigatório.")
        @Size(max = 120, message = "O motivo pode ter no máximo 120 caracteres.")
        String motivo
) {
}
