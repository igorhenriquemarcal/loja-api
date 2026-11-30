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

    @Enumerated(EnumType.STRING)
    private StatusCaixa status;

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

    // encerra o turno
    public void fechar() {
        garantirAberto();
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

    public StatusCaixa getStatus() {
        return status;
    }
}
