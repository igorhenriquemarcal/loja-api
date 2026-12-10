package br.com.igor.loja_api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import br.com.igor.loja_api.modelo.Perfil;

// POST /usuarios  (só gerente)
// ex.: { "login": "ana", "nome": "Ana Souza", "senha": "uma-senha-boa", "perfil": "OPERADOR" }
public record NovoUsuarioRequest(

        // só letras minúsculas, números, ponto, traço e sublinhado: fácil de digitar no caixa
        @NotBlank(message = "O login é obrigatório.")
        @Pattern(regexp = "[a-z0-9._-]{3,50}",
                message = "O login deve ter de 3 a 50 caracteres: letras minúsculas, números, ponto, traço ou _.")
        String login,

        @NotBlank(message = "O nome é obrigatório.")
        @Size(max = 100, message = "O nome pode ter no máximo 100 caracteres.")
        String nome,

        @NotNull(message = "A senha é obrigatória.")
        @Size(min = 8, max = 72, message = "A senha deve ter de 8 a 72 caracteres.")   // 72: limite do BCrypt
        String senha,

        @NotNull(message = "O perfil é obrigatório (OPERADOR ou GERENTE).")
        Perfil perfil
) {
}
