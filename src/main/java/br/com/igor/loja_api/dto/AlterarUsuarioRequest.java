package br.com.igor.loja_api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import br.com.igor.loja_api.modelo.Perfil;

// PUT /usuarios/{id}  (só gerente). O login não muda; a senha tem endpoint próprio
// ex.: { "nome": "Ana Souza", "perfil": "GERENTE", "ativo": true }
public record AlterarUsuarioRequest(

        @NotBlank(message = "O nome é obrigatório.")
        @Size(max = 100, message = "O nome pode ter no máximo 100 caracteres.")
        String nome,

        @NotNull(message = "O perfil é obrigatório (OPERADOR ou GERENTE).")
        Perfil perfil,

        // Boolean (e não boolean) para saber se o campo veio ou não
        @NotNull(message = "Informe se o usuário está ativo.")
        Boolean ativo
) {
}
