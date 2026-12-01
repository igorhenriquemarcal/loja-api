package br.com.igor.loja_api.repositorio;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import br.com.igor.loja_api.modelo.Produto;

public interface ProdutoRepository extends JpaRepository<Produto, Integer> {

    // o Spring monta a busca sozinho, só pelo nome do método.
    // com Pageable no fim e Page na volta, ele faz DUAS consultas:
    // uma com LIMIT/OFFSET (os itens da página) e um COUNT (o total, para saber quantas páginas existem)
    Page<Produto> findByNomeContainingIgnoreCase(String nome, Pageable pageable);

    // SELECT ... WHERE codigo_barras = ?   (Optional: pode não achar)
    Optional<Produto> findByCodigoBarras(String codigoBarras);

    // já existe algum produto com esse código de barras?
    boolean existsByCodigoBarras(String codigoBarras);

    // já existe OUTRO produto (código diferente) com esse código de barras?
    boolean existsByCodigoBarrasAndCodigoNot(String codigoBarras, int codigo);
}