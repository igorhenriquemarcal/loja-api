package br.com.igor.loja_api.seguranca;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import br.com.igor.loja_api.modelo.Usuario;
import br.com.igor.loja_api.repositorio.UsuarioRepository;

// a "ponte" entre o NOSSO usuário (tabela usuario) e o Spring Security.
// no login, o Spring Security chama loadUserByUsername("ana") e recebe de volta:
// o login, o hash da senha (ele mesmo confere a senha digitada) e o cargo (ROLE_GERENTE...)
@Service
public class UsuarioDetailsService implements UserDetailsService {

    private final UsuarioRepository usuarioRepository;

    public UsuarioDetailsService(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String login) throws UsernameNotFoundException {
        Usuario usuario = usuarioRepository.findByLogin(login)
                .orElseThrow(() -> new UsernameNotFoundException("Usuário " + login + " não existe."));

        return User.withUsername(usuario.getLogin())
                .password(usuario.getSenhaHash())
                .roles(usuario.getPerfil().name())   // vira a "autoridade" ROLE_GERENTE ou ROLE_OPERADOR
                .disabled(!usuario.isAtivo())          // usuário desativado não entra
                .build();
    }
}
