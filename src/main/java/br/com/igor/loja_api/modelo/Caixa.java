package br.com.igor.loja_api.modelo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;

// um TURNO de caixa: "o Caixa 1 foi aberto pela Ana às 8h com R$ 100 de troco e fechado às 14h".
// o mesmo caixa físico (numero 1) tem vários turnos ao longo do dia; cada turno é um registro aqui
@Entity
public class Caixa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // qual caixa físico (o "Caixa 1", o "Caixa 2" da loja)
    private int numero;

    // quem está operando (por enquanto só o nome; usuários de verdade vêm na Fase 4)
    private String operador;

    // o "fundo de troco": dinheiro que já está na gaveta quando o turno começa
    @Column(precision = 10, scale = 2)
    private BigDecimal valorAbertura;

    private LocalDateTime dataHoraAbertura;

    private LocalDateTime dataHoraFechamento;

    // quanto o operador contou na gaveta ao fechar (vazio enquanto aberto)
    @Column(precision = 10, scale = 2)
    private BigDecimal valorContado;

    // contado - esperado: a "quebra de caixa" (negativo = faltou dinheiro, positivo = sobrou)
    @Column(precision = 10, scale = 2)
    private BigDecimal diferenca;

    @Enumerated(EnumType.STRING)
    private StatusCaixa status;

    // sangrias e suprimentos do turno
    @OneToMany(mappedBy = "caixa", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<MovimentacaoCaixa> movimentacoes = new ArrayList<>();

    // construtor vazio exigido pelo JPA
    protected Caixa() {
    }

    public Caixa(int numero, String operador, BigDecimal valorAbertura) {
        this.numero = numero;
        this.operador = operador;
        this.valorAbertura = valorAbertura;
        this.dataHoraAbertura = LocalDateTime.now();
        this.status = StatusCaixa.ABERTO;
    }

    // põe dinheiro na gaveta (reforço de troco)
    public MovimentacaoCaixa registrarSuprimento(BigDecimal valor, String motivo) {
        garantirAberto();
        MovimentacaoCaixa suprimento = new MovimentacaoCaixa(this, TipoMovimentacao.SUPRIMENTO, valor, motivo);
        movimentacoes.add(suprimento);
        return suprimento;
    }

    // tira dinheiro da gaveta (leva para o cofre).
    // não dá para tirar mais do que existe lá dentro!
    // dinheiroDasVendas vem de fora porque o Caixa não conhece as vendas (quem sabe é o service)
    public MovimentacaoCaixa registrarSangria(BigDecimal valor, String motivo, BigDecimal dinheiroDasVendas) {
        garantirAberto();

        BigDecimal disponivel = dinheiroEmGaveta(dinheiroDasVendas);
        if (valor.compareTo(disponivel) > 0) {
            throw new IllegalArgumentException("Sangria de R$ " + valor + " é maior que o dinheiro na gaveta (R$ "
                    + disponivel + ").");
        }

        MovimentacaoCaixa sangria = new MovimentacaoCaixa(this, TipoMovimentacao.SANGRIA, valor, motivo);
        movimentacoes.add(sangria);
        return sangria;
    }

    // quanto dinheiro (em espécie) deveria ter na gaveta agora:
    // fundo de troco + suprimentos - sangrias + dinheiro líquido das vendas (já descontado o troco)
    public BigDecimal dinheiroEmGaveta(BigDecimal dinheiroDasVendas) {
        return valorAbertura
                .add(getTotal(TipoMovimentacao.SUPRIMENTO))
                .subtract(getTotal(TipoMovimentacao.SANGRIA))
                .add(dinheiroDasVendas);
    }

    // soma das movimentações de um tipo
    public BigDecimal getTotal(TipoMovimentacao tipo) {
        BigDecimal soma = BigDecimal.ZERO;
        for (MovimentacaoCaixa movimentacao : movimentacoes) {
            if (movimentacao.getTipo() == tipo) {
                soma = soma.add(movimentacao.getValor());
            }
        }
        return soma;
    }

    public List<MovimentacaoCaixa> getMovimentacoes() {
        return movimentacoes;
    }

    // encerra o turno com a CONFERÊNCIA: o operador conta o dinheiro da gaveta e informa o valor.
    // a diferença é REGISTRADA (não impede o fechamento): negativa = faltou, positiva = sobrou
    public void fechar(BigDecimal valorContado, BigDecimal dinheiroEsperado) {
        garantirAberto();
        this.valorContado = valorContado;
        this.diferenca = valorContado.subtract(dinheiroEsperado);
        status = StatusCaixa.FECHADO;
        dataHoraFechamento = LocalDateTime.now();
    }

    // usado aqui e pela Venda: caixa fechado não aceita mais nada
    public void garantirAberto() {
        if (status != StatusCaixa.ABERTO) {
            throw new IllegalArgumentException("O caixa " + numero + " (turno " + id + ") está FECHADO.");
        }
    }

    public boolean estaAberto() {
        return status == StatusCaixa.ABERTO;
    }

    public Long getId() {
        return id;
    }

    public int getNumero() {
        return numero;
    }

    public String getOperador() {
        return operador;
    }

    public BigDecimal getValorAbertura() {
        return valorAbertura;
    }

    public LocalDateTime getDataHoraAbertura() {
        return dataHoraAbertura;
    }

    public LocalDateTime getDataHoraFechamento() {
        return dataHoraFechamento;
    }

    public BigDecimal getValorContado() {
        return valorContado;
    }

    public BigDecimal getDiferenca() {
        return diferenca;
    }

    public StatusCaixa getStatus() {
        return status;
    }
}
