package br.com.igor.loja_api.controller;

import io.swagger.v3.oas.annotations.tags.Tag;

import java.security.Principal;
import java.util.List;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.igor.loja_api.dto.AlterarUsuarioRequest;
import br.com.igor.loja_api.dto.NovoUsuarioRequest;
import br.com.igor.loja_api.dto.RedefinirSenhaRequest;
import br.com.igor.loja_api.dto.TrocarSenhaRequest;
import br.com.igor.loja_api.dto.UsuarioResponse;
import br.com.igor.loja_api.servico.UsuarioService;

// o garçom dos usuários.
// /usuarios/eu e /usuarios/eu/senha: qualquer um logado. O resto: só gerente (ver SegurancaConfig)
@Tag(name = "Usuários", description = "Quem sou eu e trocar a própria senha (todos). Listar, cadastrar, editar e redefinir senha: só gerente.")
@RestController
@RequestMapping("/usuarios")
public class UsuarioController {

    private final UsuarioService usuarioService;

    public UsuarioController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    // GET /usuarios/eu  -> quem está logado agora (as telas mostram o nome no topo)
    // Principal = "o dono da sessão": o Spring entrega aqui quem fez o login
    @GetMapping("/eu")
    public UsuarioResponse eu(Principal principal) {
        return usuarioService.eu(principal.getName());
    }

    // POST /usuarios/eu/senha  -> troca a PRÓPRIA senha  { "senhaAtual": "...", "novaSenha": "..." }
    @PostMapping("/eu/senha")
    public ResponseEntity<Void> trocarMinhaSenha(@Valid @RequestBody TrocarSenhaRequest dados, Principal principal) {
        usuarioService.trocarPropriaSenha(principal.getName(), dados.senhaAtual(), dados.novaSenha());
        return ResponseEntity.noContent().build();   // 204: deu certo, não há nada para devolver
    }

    // GET /usuarios  -> todos os usuários (ativos primeiro)
    @GetMapping
    public List<UsuarioResponse> listar() {
        return usuarioService.listar();
    }

    // POST /usuarios  -> cadastra  { "login": "ana", "nome": "Ana", "senha": "...", "perfil": "OPERADOR" }
    @PostMapping
    public ResponseEntity<UsuarioResponse> criar(@Valid @RequestBody NovoUsuarioRequest dados) {
        return ResponseEntity.status(HttpStatus.CREATED).body(usuarioService.criar(dados));   // 201
    }

    // PUT /usuarios/5  -> muda nome, cargo e situação  { "nome": "...", "perfil": "GERENTE", "ativo": true }
    @PutMapping("/{id}")
    public UsuarioResponse alterar(@PathVariable Long id, @Valid @RequestBody AlterarUsuarioRequest dados,
                                   Principal principal) {
        return usuarioService.alterar(id, dados, principal.getName());
    }

    // POST /usuarios/5/senha  -> o gerente define uma senha nova para quem esqueceu  { "novaSenha": "..." }
    @PostMapping("/{id}/senha")
    public ResponseEntity<Void> redefinirSenha(@PathVariable Long id, @Valid @RequestBody RedefinirSenhaRequest dados) {
        usuarioService.redefinirSenha(id, dados.novaSenha());
        return ResponseEntity.noContent().build();   // 204
    }
}
