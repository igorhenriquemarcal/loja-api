package br.com.igor.loja_api.repositorio;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import br.com.igor.loja_api.modelo.MovimentacaoEstoque;

public interface MovimentacaoEstoqueRepository extends JpaRepository<MovimentacaoEstoque, Long> {

    // o histórico de um produto, do mais novo para o mais antigo
    // (ProdutoCodigo = campo "codigo" dentro do campo "produto")
    List<MovimentacaoEstoque> findByProdutoCodigoOrderByDataHoraDescIdDesc(int codigo);

    // o produto já tem alguma movimentação? (aí não pode ser apagado)
    boolean existsByProdutoCodigo(int codigo);
}
