package br.com.igor.loja_api.dto;

import br.com.igor.loja_api.modelo.Perfil;
import br.com.igor.loja_api.modelo.Usuario;

// como o usuário aparece no JSON: SEM o hash da senha (é por isso que nunca devolvemos a entidade direto)
public record UsuarioResponse(
        Long id,
        String login,
        String nome,
        Perfil perfil,
        boolean ativo
) {

    public static UsuarioResponse de(Usuario usuario) {
        return new UsuarioResponse(usuario.getId(), usuario.getLogin(), usuario.getNome(),
                usuario.getPerfil(), usuario.isAtivo());
    }
}
