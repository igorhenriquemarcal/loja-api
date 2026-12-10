package br.com.igor.loja_api.servico;

import java.util.List;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.igor.loja_api.dto.AlterarUsuarioRequest;
import br.com.igor.loja_api.dto.NovoUsuarioRequest;
import br.com.igor.loja_api.dto.UsuarioResponse;
import br.com.igor.loja_api.excecao.RecursoNaoEncontradoException;
import br.com.igor.loja_api.modelo.Perfil;
import br.com.igor.loja_api.modelo.Usuario;
import br.com.igor.loja_api.repositorio.UsuarioRepository;

// a cozinha dos usuários: cadastro, edição, senhas.
// QUEM pode chamar cada método (gerente ou qualquer um) é decidido no SegurancaConfig;
// aqui ficam as regras que dependem dos DADOS (ex.: "não pode desativar o último gerente")
@Service
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    public UsuarioService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<UsuarioResponse> listar() {
        return usuarioRepository.findAllByOrderByAtivoDescNomeAsc().stream()
                .map(UsuarioResponse::de)
                .toList();
    }

    @Transactional(readOnly = true)
    public UsuarioResponse eu(String login) {
        return UsuarioResponse.de(buscarPorLogin(login));
    }

    @Transactional
    public UsuarioResponse criar(NovoUsuarioRequest dados) {
        if (usuarioRepository.existsByLogin(dados.login())) {
            throw new IllegalArgumentException("Já existe um usuário com o login " + dados.login() + ".");
        }
        // a senha digitada vira hash AQUI e nunca é guardada nem devolvida como texto
        Usuario usuario = new Usuario(dados.login(), dados.nome().trim(),
                passwordEncoder.encode(dados.senha()), dados.perfil());
        return UsuarioResponse.de(usuarioRepository.save(usuario));
    }

    // loginDeQuemPediu: o gerente logado (para a regra "não pode mexer no próprio cargo/situação")
    @Transactional
    public UsuarioResponse alterar(Long id, AlterarUsuarioRequest dados, String loginDeQuemPediu) {
        Usuario usuario = buscar(id);
        boolean ehEleMesmo = usuario.getLogin().equals(loginDeQuemPediu);
        boolean vaiDeixarDeSerGerenteAtivo = usuario.ehGerenteAtivo()
                && (dados.perfil() != Perfil.GERENTE || !dados.ativo());

        // 1. ninguém se desativa nem se rebaixa sozinho (evita se trancar para fora sem querer)
        if (ehEleMesmo && (!dados.ativo() || dados.perfil() != usuario.getPerfil())) {
            throw new IllegalArgumentException("Você não pode mudar o próprio cargo nem se desativar. Peça a outro gerente.");
        }

        // 2. a loja nunca pode ficar sem nenhum gerente ativo (senão ninguém mais administra nada)
        if (vaiDeixarDeSerGerenteAtivo && usuarioRepository.countByPerfilAndAtivoTrue(Perfil.GERENTE) <= 1) {
            throw new IllegalArgumentException("A loja precisa de pelo menos um gerente ativo.");
        }

        usuario.alterarNome(dados.nome().trim());
        usuario.alterarPerfil(dados.perfil());
        if (dados.ativo()) {
            usuario.ativar();
        } else {
            usuario.desativar();
        }
        return UsuarioResponse.de(usuario);   // @Transactional: a mudança é gravada ao terminar o método
    }

    // o gerente define uma senha nova para alguém que esqueceu
    @Transactional
    public void redefinirSenha(Long id, String novaSenha) {
        buscar(id).trocarSenhaHash(passwordEncoder.encode(novaSenha));
    }

    // qualquer um troca a PRÓPRIA senha, desde que acerte a atual
    @Transactional
    public void trocarPropriaSenha(String login, String senhaAtual, String novaSenha) {
        Usuario usuario = buscarPorLogin(login);
        // matches(digitada, hash): o BCrypt embaralha a digitada com o MESMO sal guardado no hash e compara
        if (!passwordEncoder.matches(senhaAtual, usuario.getSenhaHash())) {
            throw new IllegalArgumentException("A senha atual está incorreta.");
        }
        if (senhaAtual.equals(novaSenha)) {
            throw new IllegalArgumentException("A nova senha precisa ser diferente da atual.");
        }
        usuario.trocarSenhaHash(passwordEncoder.encode(novaSenha));
    }

    private Usuario buscar(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário " + id + " não encontrado."));
    }

    private Usuario buscarPorLogin(String login) {
        return usuarioRepository.findByLogin(login)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário " + login + " não encontrado."));
    }
}
