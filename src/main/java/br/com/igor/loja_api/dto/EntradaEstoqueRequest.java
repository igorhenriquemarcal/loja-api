package br.com.igor.loja_api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

// POST /produtos/{codigo}/estoque/entradas
// ex.: { "quantidade": 10, "motivo": "NF 1234 do fornecedor" }
public record EntradaEstoqueRequest(

        // Integer (e não int): assim dá para saber se o campo NÃO veio (null) e avisar
        @NotNull(message = "A quantidade é obrigatória.")
        @Positive(message = "A quantidade deve ser maior que zero.")
        Integer quantidade,

        @NotBlank(message = "O motivo é obrigatório.")
        @Size(max = 120, message = "O motivo pode ter no máximo 120 caracteres.")
        String motivo
) {
}
