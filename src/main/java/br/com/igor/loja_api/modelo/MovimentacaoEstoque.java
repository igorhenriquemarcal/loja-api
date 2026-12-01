package br.com.igor.loja_api.modelo;

import java.time.LocalDateTime;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

// uma linha do "caderno do estoque" (o kardex): cada vez que o estoque muda, nasce uma.
// ninguém altera nem apaga uma movimentação: se errou, faz outra corrigindo (como no extrato do banco)
@Entity
public class MovimentacaoEstoque {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // MUITAS movimentações para UM produto
    @ManyToOne(optional = false)
    @JoinColumn(name = "produto_codigo")
    private Produto produto;

    @Enumerated(EnumType.STRING)
    private TipoMovimentacaoEstoque tipo;

    // com sinal: +10 numa entrada, -2 numa venda
    private int quantidade;

    // a "foto" de antes e depois: dá para conferir a conta de cada linha
    private int estoqueAnterior;
    private int estoqueNovo;

    private String motivo;

    // de qual venda veio (só nas movimentações VENDA e ESTORNO_VENDA)
    private Long vendaId;

    private LocalDateTime dataHora;

    protected MovimentacaoEstoque() {
    }

    // ATENÇÃO: criar DEPOIS de mudar o estoque do produto.
    // o estoque atual é o "novo", e o anterior é o novo menos o que mudou
    public MovimentacaoEstoque(Produto produto, TipoMovimentacaoEstoque tipo, int quantidade,
                               String motivo, Long vendaId) {
        this.produto = produto;
        this.tipo = tipo;
        this.quantidade = quantidade;
        this.estoqueNovo = produto.getEstoque();
        this.estoqueAnterior = estoqueNovo - quantidade;
        this.motivo = motivo;
        this.vendaId = vendaId;
        this.dataHora = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Produto getProduto() {
        return produto;
    }

    public TipoMovimentacaoEstoque getTipo() {
        return tipo;
    }

    public int getQuantidade() {
        return quantidade;
    }

    public int getEstoqueAnterior() {
        return estoqueAnterior;
    }

    public int getEstoqueNovo() {
        return estoqueNovo;
    }

    public String getMotivo() {
        return motivo;
    }

    public Long getVendaId() {
        return vendaId;
    }

    public LocalDateTime getDataHora() {
        return dataHora;
    }
}
