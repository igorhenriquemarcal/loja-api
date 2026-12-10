package br.com.igor.loja_api.repositorio;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import br.com.igor.loja_api.modelo.Perfil;
import br.com.igor.loja_api.modelo.Usuario;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    // SELECT ... WHERE login = ?   (é por ele que o Spring Security procura quem está entrando)
    Optional<Usuario> findByLogin(String login);

    boolean existsByLogin(String login);

    // quantos gerentes ATIVOS existem (a loja nunca pode ficar sem nenhum)
    long countByPerfilAndAtivoTrue(Perfil perfil);

    // a lista da tela: ativos primeiro, depois por nome
    List<Usuario> findAllByOrderByAtivoDescNomeAsc();
}
