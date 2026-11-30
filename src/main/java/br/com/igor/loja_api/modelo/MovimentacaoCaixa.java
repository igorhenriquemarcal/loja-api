package br.com.igor.loja_api.modelo;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

// um registro de sangria ou suprimento: "14h10, SANGRIA de R$ 500,00, motivo: cofre"
@Entity
public class MovimentacaoCaixa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "caixa_id")
    private Caixa caixa;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoMovimentacao tipo;

    @Column(precision = 10, scale = 2, nullable = false)
    private BigDecimal valor;

    private String motivo;

    private LocalDateTime dataHora;

    // construtor vazio exigido pelo JPA
    protected MovimentacaoCaixa() {
    }

    public MovimentacaoCaixa(Caixa caixa, TipoMovimentacao tipo, BigDecimal valor, String motivo) {
        this.caixa = caixa;
        this.tipo = tipo;
        this.valor = valor;
        this.motivo = motivo;
        this.dataHora = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Caixa getCaixa() {
        return caixa;
    }

    public TipoMovimentacao getTipo() {
        return tipo;
    }

    public BigDecimal getValor() {
        return valor;
    }

    public String getMotivo() {
        return motivo;
    }

    public LocalDateTime getDataHora() {
        return dataHora;
    }
}
