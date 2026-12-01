package br.com.igor.loja_api.servico;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.igor.loja_api.dto.AjusteEstoqueRequest;
import br.com.igor.loja_api.dto.EntradaEstoqueRequest;
import br.com.igor.loja_api.dto.MovimentacaoEstoqueResponse;
import br.com.igor.loja_api.dto.PaginaResponse;
import br.com.igor.loja_api.excecao.RecursoNaoEncontradoException;
import br.com.igor.loja_api.modelo.ItemVenda;
import br.com.igor.loja_api.modelo.MovimentacaoEstoque;
import br.com.igor.loja_api.modelo.Produto;
import br.com.igor.loja_api.modelo.TipoMovimentacaoEstoque;
import br.com.igor.loja_api.modelo.Venda;
import br.com.igor.loja_api.repositorio.MovimentacaoEstoqueRepository;
import br.com.igor.loja_api.repositorio.ProdutoRepository;

// a cozinha do estoque: toda mudança de estoque passa por aqui e vira uma linha no histórico
@Service
public class EstoqueService {

    private final ProdutoRepository produtoRepository;
    private final MovimentacaoEstoqueRepository movimentacaoRepository;

    public EstoqueService(ProdutoRepository produtoRepository,
                          MovimentacaoEstoqueRepository movimentacaoRepository) {
        this.produtoRepository = produtoRepository;
        this.movimentacaoRepository = movimentacaoRepository;
    }

    // mercadoria chegou do fornecedor
    @Transactional
    public MovimentacaoEstoqueResponse darEntrada(int codigo, EntradaEstoqueRequest dados) {
        Produto produto = buscarProduto(codigo);
        produto.adicionarEstoque(dados.quantidade());
        return MovimentacaoEstoqueResponse.de(registrar(produto, TipoMovimentacaoEstoque.ENTRADA,
                dados.quantidade(), dados.motivo().trim(), null));
    }

    // inventário: o estoque passa a ser o que foi contado
    @Transactional
    public MovimentacaoEstoqueResponse ajustar(int codigo, AjusteEstoqueRequest dados) {
        Produto produto = buscarProduto(codigo);
        int diferenca = produto.ajustarEstoque(dados.quantidadeContada());
        return MovimentacaoEstoqueResponse.de(registrar(produto, TipoMovimentacaoEstoque.AJUSTE,
                diferenca, dados.motivo().trim(), null));
    }

    @Transactional(readOnly = true)
    public PaginaResponse<MovimentacaoEstoqueResponse> historico(int codigo, Pageable pageable) {
        buscarProduto(codigo);   // 404 se o produto não existe (em vez de página vazia)
        return PaginaResponse.de(movimentacaoRepository.findByProdutoCodigo(codigo, pageable),
                MovimentacaoEstoqueResponse::de);
    }

    // chamado pelo VendaService DEPOIS de venda.finalizar() (o estoque já baixou)
    public void registrarVenda(Venda venda) {
        for (ItemVenda item : venda.getItens()) {
            registrar(item.getProduto(), TipoMovimentacaoEstoque.VENDA, -item.getQuantidade(),
                    "Venda nº " + venda.getId(), venda.getId());
        }
    }

    // chamado pelo VendaService DEPOIS de cancelar uma venda que estava FINALIZADA
    public void registrarEstorno(Venda venda) {
        for (ItemVenda item : venda.getItens()) {
            registrar(item.getProduto(), TipoMovimentacaoEstoque.ESTORNO_VENDA, item.getQuantidade(),
                    "Cancelamento da venda nº " + venda.getId(), venda.getId());
        }
    }

    // produto recém-cadastrado que já chega com estoque
    public void registrarEstoqueInicial(Produto produto) {
        if (produto.getEstoque() > 0) {
            registrar(produto, TipoMovimentacaoEstoque.ENTRADA, produto.getEstoque(), "Estoque inicial", null);
        }
    }

    public boolean temHistorico(int codigo) {
        return movimentacaoRepository.existsByProdutoCodigo(codigo);
    }

    // devolve a movimentação gravada; quem precisa responder à API converte com MovimentacaoEstoqueResponse.de
    private MovimentacaoEstoque registrar(Produto produto, TipoMovimentacaoEstoque tipo, int quantidade,
                                          String motivo, Long vendaId) {
        return movimentacaoRepository.save(new MovimentacaoEstoque(produto, tipo, quantidade, motivo, vendaId));
    }

    private Produto buscarProduto(int codigo) {
        return produtoRepository.findById(codigo)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Produto " + codigo + " não encontrado."));
    }
}
