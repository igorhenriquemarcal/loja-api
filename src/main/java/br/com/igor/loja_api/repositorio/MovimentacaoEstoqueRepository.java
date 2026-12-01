package br.com.igor.loja_api.repositorio;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import br.com.igor.loja_api.modelo.MovimentacaoEstoque;

public interface MovimentacaoEstoqueRepository extends JpaRepository<MovimentacaoEstoque, Long> {

    // o histórico de um produto, uma página por vez
    // (ProdutoCodigo = campo "codigo" dentro do campo "produto").
    // a ORDEM agora vem dentro do Pageable (o controller define: mais novo primeiro)
    Page<MovimentacaoEstoque> findByProdutoCodigo(int codigo, Pageable pageable);

    // o produto já tem alguma movimentação? (aí não pode ser apagado)
    boolean existsByProdutoCodigo(int codigo);
}
