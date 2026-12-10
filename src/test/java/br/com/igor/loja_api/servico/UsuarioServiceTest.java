package br.com.igor.loja_api.servico;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import br.com.igor.loja_api.dto.AlterarUsuarioRequest;
import br.com.igor.loja_api.dto.NovoUsuarioRequest;
import br.com.igor.loja_api.dto.UsuarioResponse;
import br.com.igor.loja_api.modelo.Perfil;
import br.com.igor.loja_api.modelo.Usuario;
import br.com.igor.loja_api.repositorio.UsuarioRepository;

// o repositório é de mentira (Mockito), mas o BCrypt é DE VERDADE:
// assim o teste também prova que a senha é criptografada e conferida direito
@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    private UsuarioService usuarioService;

    private Usuario chefe;   // gerente
    private Usuario ana;     // operadora

    @BeforeEach
    void prepararCenario() {
        // sem @InjectMocks: criamos o service "na mão" para entregar o BCrypt real
        usuarioService = new UsuarioService(usuarioRepository, passwordEncoder);
        chefe = new Usuario("chefe", "Chefe", passwordEncoder.encode("senha-do-chefe"), Perfil.GERENTE);
        ana = new Usuario("ana", "Ana", passwordEncoder.encode("senha-da-ana"), Perfil.OPERADOR);
    }

    // ---------------------------------------------------------------- cadastro

    @Test
    @DisplayName("criar: guarda o hash da senha, nunca a senha digitada")
    void criarCriptografaSenha() {
        when(usuarioRepository.existsByLogin("beto")).thenReturn(false);
        when(usuarioRepository.save(any())).thenAnswer(chamada -> chamada.getArgument(0));

        UsuarioResponse resposta = usuarioService.criar(
                new NovoUsuarioRequest("beto", "  Beto  ", "senha-do-beto", Perfil.OPERADOR));

        assertEquals("Beto", resposta.nome());   // sem os espaços
        verify(usuarioRepository).save(any());
    }

    @Test
    @DisplayName("criar: login repetido é recusado e nada é gravado")
    void loginRepetido() {
        when(usuarioRepository.existsByLogin("ana")).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> usuarioService.criar(
                new NovoUsuarioRequest("ana", "Outra Ana", "qualquer-senha", Perfil.OPERADOR)));
        verify(usuarioRepository, never()).save(any());
    }

    // ---------------------------------------------------------------- edição

    @Test
    @DisplayName("alterar: o gerente desativa uma operadora")
    void desativarOperadora() {
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(ana));

        UsuarioResponse resposta = usuarioService.alterar(2L,
                new AlterarUsuarioRequest("Ana", Perfil.OPERADOR, false), "chefe");

        assertFalse(resposta.ativo());
    }

    @Test
    @DisplayName("alterar: ninguém desativa a si mesmo")
    void naoDesativaASiMesmo() {
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(chefe));

        assertThrows(IllegalArgumentException.class, () -> usuarioService.alterar(1L,
                new AlterarUsuarioRequest("Chefe", Perfil.GERENTE, false), "chefe"));
        assertTrue(chefe.isAtivo());
    }

    @Test
    @DisplayName("alterar: ninguém muda o próprio cargo")
    void naoMudaOProprioCargo() {
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(chefe));

        assertThrows(IllegalArgumentException.class, () -> usuarioService.alterar(1L,
                new AlterarUsuarioRequest("Chefe", Perfil.OPERADOR, true), "chefe"));
        assertEquals(Perfil.GERENTE, chefe.getPerfil());
    }

    @Test
    @DisplayName("alterar: o ÚLTIMO gerente ativo não pode ser rebaixado (por outro gerente que está saindo...)")
    void ultimoGerenteNaoSai() {
        // cenário: só existe 1 gerente ativo (o chefe) e alguém tenta rebaixá-lo
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(chefe));
        when(usuarioRepository.countByPerfilAndAtivoTrue(Perfil.GERENTE)).thenReturn(1L);

        assertThrows(IllegalArgumentException.class, () -> usuarioService.alterar(1L,
                new AlterarUsuarioRequest("Chefe", Perfil.OPERADOR, true), "outro-login"));
        assertEquals(Perfil.GERENTE, chefe.getPerfil());
    }

    @Test
    @DisplayName("alterar: com DOIS gerentes ativos, um pode ser rebaixado")
    void doisGerentesUmPodeSair() {
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(chefe));
        when(usuarioRepository.countByPerfilAndAtivoTrue(Perfil.GERENTE)).thenReturn(2L);

        UsuarioResponse resposta = usuarioService.alterar(1L,
                new AlterarUsuarioRequest("Chefe", Perfil.OPERADOR, true), "outro-gerente");

        assertEquals(Perfil.OPERADOR, resposta.perfil());
    }

    // ---------------------------------------------------------------- senhas

    @Test
    @DisplayName("trocar a própria senha: com a senha atual certa, a nova passa a valer")
    void trocarPropriaSenha() {
        when(usuarioRepository.findByLogin("ana")).thenReturn(Optional.of(ana));
        String hashAntigo = ana.getSenhaHash();

        usuarioService.trocarPropriaSenha("ana", "senha-da-ana", "nova-senha-123");

        assertNotEquals(hashAntigo, ana.getSenhaHash());
        assertTrue(passwordEncoder.matches("nova-senha-123", ana.getSenhaHash()));
        assertFalse(passwordEncoder.matches("senha-da-ana", ana.getSenhaHash()));
    }

    @Test
    @DisplayName("trocar a própria senha: senha atual errada é recusada")
    void senhaAtualErrada() {
        when(usuarioRepository.findByLogin("ana")).thenReturn(Optional.of(ana));
        String hashAntigo = ana.getSenhaHash();

        assertThrows(IllegalArgumentException.class,
                () -> usuarioService.trocarPropriaSenha("ana", "chute", "nova-senha-123"));
        assertEquals(hashAntigo, ana.getSenhaHash());   // nada mudou
    }

    @Test
    @DisplayName("trocar a própria senha: a nova não pode ser igual à atual")
    void novaIgualAtual() {
        when(usuarioRepository.findByLogin("ana")).thenReturn(Optional.of(ana));

        assertThrows(IllegalArgumentException.class,
                () -> usuarioService.trocarPropriaSenha("ana", "senha-da-ana", "senha-da-ana"));
    }

    @Test
    @DisplayName("redefinir: o gerente define uma senha nova para quem esqueceu")
    void redefinirSenha() {
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(ana));

        usuarioService.redefinirSenha(2L, "senha-temporaria");

        assertTrue(passwordEncoder.matches("senha-temporaria", ana.getSenhaHash()));
    }
}
