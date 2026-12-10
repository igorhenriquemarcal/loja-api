package br.com.igor.loja_api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// POST /usuarios/eu/senha  (qualquer um logado, a PRÓPRIA senha)
// pede a senha atual: se alguém achar o PDV logado, não consegue trocar a senha do dono
public record TrocarSenhaRequest(

        @NotBlank(message = "Informe a senha atual.")
        String senhaAtual,

        @NotNull(message = "Informe a nova senha.")
        @Size(min = 8, max = 72, message = "A nova senha deve ter de 8 a 72 caracteres.")
        String novaSenha
) {
}
