package br.com.igor.loja_api.seguranca;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import br.com.igor.loja_api.modelo.Usuario;
import br.com.igor.loja_api.repositorio.UsuarioRepository;

// ajudante dos controllers: "quem está fazendo este pedido?"
// o Spring entrega o Authentication (quem logou e os cargos dele) no parâmetro do método do controller
@Component
public class UsuarioAtual {

    private final UsuarioRepository usuarioRepository;

    public UsuarioAtual(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    // o nome bonito ("Ana Souza"), e não o login ("ana")
    public String nome(Authentication autenticacao) {
        return usuarioRepository.findByLogin(autenticacao.getName())
                .map(Usuario::getNome)
                .orElse(autenticacao.getName());
    }

    // o Spring guarda o cargo como "ROLE_GERENTE" (o .roles("GERENTE") do UsuarioDetailsService põe o prefixo)
    public static boolean ehGerente(Authentication autenticacao) {
        return autenticacao != null && autenticacao.getAuthorities().stream()
                .anyMatch(cargo -> cargo.getAuthority().equals("ROLE_GERENTE"));
    }
}
