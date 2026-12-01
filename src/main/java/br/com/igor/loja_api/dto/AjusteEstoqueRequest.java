package br.com.igor.loja_api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

// POST /produtos/{codigo}/estoque/ajustes  (inventário)
// ex.: { "quantidadeContada": 45, "motivo": "2 pacotes rasgados" }
// o operador informa quanto TEM na prateleira; o sistema calcula a diferença
public record AjusteEstoqueRequest(

        @NotNull(message = "A quantidade contada é obrigatória.")
        @PositiveOrZero(message = "A quantidade contada não pode ser negativa.")
        Integer quantidadeContada,

        @NotBlank(message = "O motivo é obrigatório.")
        @Size(max = 120, message = "O motivo pode ter no máximo 120 caracteres.")
        String motivo
) {
}
