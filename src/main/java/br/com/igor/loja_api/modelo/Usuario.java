package br.com.igor.loja_api.modelo;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

// quem pode entrar no PDV
@Entity
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String login;

    @Column(nullable = false, length = 100)
    private String nome;

    // o hash BCrypt da senha, NUNCA a senha digitada.
    // só o UsuarioDetailsService usa o getter, para o Spring Security conferir a senha no login.
    // ele nunca vai para o JSON: as respostas da API usam DTOs sem este campo
    @Column(name = "senha_hash", nullable = false, length = 100)
    private String senhaHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Perfil perfil;

    @Column(nullable = false)
    private boolean ativo = true;

    private LocalDateTime criadoEm;

    protected Usuario() {
    }

    // quem cria o usuário já entrega a senha CRIPTOGRAFADA (o PasswordEncoder faz isso no service)
    public Usuario(String login, String nome, String senhaHash, Perfil perfil) {
        this.login = login;
        this.nome = nome;
        this.senhaHash = senhaHash;
        this.perfil = perfil;
        this.criadoEm = LocalDateTime.now();
    }

    // o login NÃO muda depois de criado (é como a "matrícula"); nome, cargo, situação e senha mudam
    public void alterarNome(String nome) {
        this.nome = nome;
    }

    public void alterarPerfil(Perfil perfil) {
        this.perfil = perfil;
    }

    // desativar em vez de apagar: caixas e vendas antigas continuam com o nome de quem trabalhou
    public void ativar() {
        this.ativo = true;
    }

    public void desativar() {
        this.ativo = false;
    }

    // recebe o hash JÁ criptografado (quem criptografa é o PasswordEncoder, no service)
    public void trocarSenhaHash(String novoHash) {
        this.senhaHash = novoHash;
    }

    public boolean ehGerenteAtivo() {
        return ativo && perfil == Perfil.GERENTE;
    }

    public Long getId() {
        return id;
    }

    public String getLogin() {
        return login;
    }

    public String getNome() {
        return nome;
    }

    public String getSenhaHash() {
        return senhaHash;
    }

    public Perfil getPerfil() {
        return perfil;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public LocalDateTime getCriadoEm() {
        return criadoEm;
    }
}
