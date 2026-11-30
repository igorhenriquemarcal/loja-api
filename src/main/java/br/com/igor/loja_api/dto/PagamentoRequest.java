package br.com.igor.loja_api.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import br.com.igor.loja_api.modelo.FormaPagamento;

// a "ficha" que chega no POST /vendas/{id}/pagamentos
// ex.: { "forma": "PIX", "valor": 100.00 }
public record PagamentoRequest(

        // o Spring converte o texto "PIX" para FormaPagamento.PIX sozinho
        @NotNull(message = "A forma de pagamento é obrigatória.")
        FormaPagamento forma,

        @NotNull(message = "O valor é obrigatório.")
        @Positive(message = "O valor deve ser maior que zero.")
        @Digits(integer = 8, fraction = 2, message = "O valor deve ter no máximo 2 casas decimais.")
        BigDecimal valor
) {
}
