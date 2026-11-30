package br.com.igor.loja_api.modelo;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

// uma parte do pagamento: "R$ 100,00 no PIX" e "R$ 50,00 em dinheiro" são dois Pagamentos da mesma venda
@Entity
public class Pagamento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "venda_id")
    private Venda venda;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private FormaPagamento forma;

    @Column(precision = 10, scale = 2, nullable = false)
    private BigDecimal valor;

    // construtor vazio exigido pelo JPA
    protected Pagamento() {
    }

    public Pagamento(Venda venda, FormaPagamento forma, BigDecimal valor) {
        this.venda = venda;
        this.forma = forma;
        this.valor = valor;
    }

    public Long getId() {
        return id;
    }

    public Venda getVenda() {
        return venda;
    }

    public FormaPagamento getForma() {
        return forma;
    }

    public BigDecimal getValor() {
        return valor;
    }
}
