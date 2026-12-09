package br.com.igor.loja_api.controller;

import java.security.Principal;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.igor.loja_api.dto.UsuarioResponse;
import br.com.igor.loja_api.excecao.RecursoNaoEncontradoException;
import br.com.igor.loja_api.repositorio.UsuarioRepository;

@RestController
@RequestMapping("/usuarios")
public class UsuarioController {

    private final UsuarioRepository usuarioRepository;

    public UsuarioController(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    // GET /usuarios/eu  -> quem está logado agora (as telas mostram o nome no topo)
    // Principal = "o dono da sessão": o Spring entrega aqui quem fez o login
    @GetMapping("/eu")
    public UsuarioResponse eu(Principal principal) {
        return usuarioRepository.findByLogin(principal.getName())
                .map(UsuarioResponse::de)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado."));
    }
}
