package br.com.igor.loja_api.seguranca;

import java.security.SecureRandom;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import br.com.igor.loja_api.modelo.Perfil;
import br.com.igor.loja_api.modelo.Usuario;
import br.com.igor.loja_api.repositorio.UsuarioRepository;

// o problema do "ovo e da galinha": só um gerente cadastra usuários... mas quem cadastra o primeiro gerente?
// resposta: na PRIMEIRA vez que a API liga (tabela usuario vazia), ela mesma cria o usuário "gerente"
// com uma senha SORTEADA e mostra essa senha UMA vez no terminal.
// assim nenhuma senha fica escrita no código ou no GitHub.
// (ApplicationRunner = "rode isto logo depois que a aplicação terminar de ligar")
@Component
public class GerenteInicial implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(GerenteInicial.class);

    // sem letras parecidas (l, 1, O, 0) para não errar ao digitar
    private static final String CARACTERES = "abcdefghjkmnpqrstuvwxyzABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final int TAMANHO_SENHA = 12;

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    public GerenteInicial(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (usuarioRepository.count() > 0) {
            return;   // já existe alguém: não faz nada
        }

        String senha = sortearSenha();
        usuarioRepository.save(new Usuario("gerente", "Gerente", passwordEncoder.encode(senha), Perfil.GERENTE));

        log.warn("""

                =================================================================
                  PRIMEIRO ACESSO: foi criado o usuário "gerente".
                  Senha inicial: {}
                  Anote agora! Ela não aparece de novo.
                =================================================================
                """, senha);
    }

    // SecureRandom (e não Random): sorteio próprio para senhas, impossível de adivinhar
    private String sortearSenha() {
        SecureRandom sorteio = new SecureRandom();
        StringBuilder senha = new StringBuilder();
        for (int i = 0; i < TAMANHO_SENHA; i++) {
            senha.append(CARACTERES.charAt(sorteio.nextInt(CARACTERES.length())));
        }
        return senha.toString();
    }
}
