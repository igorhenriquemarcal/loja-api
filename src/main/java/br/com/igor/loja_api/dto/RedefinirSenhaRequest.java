package br.com.igor.loja_api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// POST /usuarios/{id}/senha  (só gerente): o funcionário esqueceu a senha.
// o gerente define uma nova e entrega pessoalmente; depois o funcionário troca pela tela "Minha senha"
public record RedefinirSenhaRequest(

        @NotNull(message = "Informe a nova senha.")
        @Size(min = 8, max = 72, message = "A nova senha deve ter de 8 a 72 caracteres.")
        String novaSenha
) {
}
