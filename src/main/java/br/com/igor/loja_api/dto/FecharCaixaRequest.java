package br.com.igor.loja_api.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

// a "ficha" do POST /caixas/{id}/fechar: quanto o operador CONTOU na gaveta
// ex.: { "valorContado": 185.00 }
public record FecharCaixaRequest(

        @NotNull(message = "O valor contado é obrigatório.")
        @PositiveOrZero(message = "O valor contado não pode ser negativo.")
        @Digits(integer = 8, fraction = 2, message = "O valor deve ter no máximo 2 casas decimais.")
        BigDecimal valorContado
) {
}
