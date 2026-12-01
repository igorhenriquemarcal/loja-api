package br.com.igor.loja_api.modelo;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;

@Entity
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "tipo")
public abstract class Produto {

    @Id
    private int codigo;
    private String nome;
    // dinheiro é BigDecimal, nunca double: double erra centavos (0.1 + 0.2 dá 0.30000000000000004)
    // no banco: até 10 dígitos, sendo 2 depois da vírgula (99999999,99)
    @Column(precision = 10, scale = 2)
    private BigDecimal preco;
    private int estoque;

    // o número embaixo das barrinhas (EAN-13 ou EAN-8); é o que o leitor do caixa "bipa"
    // opcional (granel não tem), mas se existir não pode repetir: unique = true
    @Column(unique = true, length = 13)
    private String codigoBarras;

    // o JPA precisa de um construtor vazio para recriar o objeto a partir do banco
    protected Produto() {
    }

    public Produto(int codigo, String nome, BigDecimal preco, int estoque) {
        this.codigo = codigo;
        this.nome = nome;
        this.preco = preco;
        this.estoque = estoque;
    }

    public int getCodigo() {
        return codigo;
    }

    public void setCodigo(int codigo) {
        this.codigo = codigo;
    }

    public String getCodigoBarras() {
        return codigoBarras;
    }

    public void setCodigoBarras(String codigoBarras) {
        this.codigoBarras = codigoBarras;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public BigDecimal getPreco() {
        return preco;
    }

    public void setPreco(BigDecimal preco) {
        this.preco = preco;
    }

    public int getEstoque() {
        return estoque;
    }

    // não existe mais setEstoque: o estoque só muda pelos métodos abaixo, que têm regra,
    // e o EstoqueService grava uma MovimentacaoEstoque para cada mudança (o histórico)

    public abstract String descricaoExtra();

    public abstract BigDecimal calcularFrete();

    // põe na prateleira: mercadoria que chegou do fornecedor (entrada)
    public void adicionarEstoque(int quantidade) {
        if (quantidade <= 0) {
            throw new IllegalArgumentException("Quantidade deve ser maior que zero.");
        }
        estoque += quantidade;
    }

    // põe de volta na prateleira (usado quando uma venda finalizada é cancelada).
    // a conta é a mesma da entrada; o nome diferente deixa claro O MOTIVO de quem chama
    public void devolverEstoque(int quantidade) {
        adicionarEstoque(quantidade);
    }

    // inventário: o operador contou a prateleira e informa quanto TEM de verdade.
    // devolve a diferença (positiva = sobrou, negativa = faltou), que vira a movimentação
    public int ajustarEstoque(int quantidadeContada) {
        if (quantidadeContada < 0) {
            throw new IllegalArgumentException("A quantidade contada não pode ser negativa.");
        }
        if (quantidadeContada == estoque) {
            throw new IllegalArgumentException("O estoque de " + nome + " já é " + estoque + ": nada para ajustar.");
        }
        int diferenca = quantidadeContada - estoque;
        estoque = quantidadeContada;
        return diferenca;
    }

    // tira da prateleira; recusa se não tiver o suficiente
    public void baixarEstoque(int quantidade) {
        if (quantidade <= 0) {
            throw new IllegalArgumentException("Quantidade deve ser maior que zero.");
        }
        if (quantidade > estoque) {
            throw new EstoqueInsuficienteException("Estoque insuficiente de " + nome + ". Disponível: " + estoque);
        }
        estoque -= quantidade;
    }
}