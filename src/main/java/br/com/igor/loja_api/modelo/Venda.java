package br.com.igor.loja_api.modelo;

import java.math.BigDecimal;
import java.math.RoundingMode;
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
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;

import br.com.igor.loja_api.excecao.RecursoNaoEncontradoException;

// a "comanda" do caixa: começa ABERTA e vai recebendo itens
@Entity
public class Venda {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // quando a venda foi aberta
    private LocalDateTime dataHora;

    // quando foi paga (fica vazio enquanto a venda está aberta)
    private LocalDateTime dataHoraFinalizacao;

    // quando foi cancelada (fica vazio se não foi)
    private LocalDateTime dataHoraCancelamento;

    // STRING: grava "ABERTA" no banco (e não 0, 1, 2), mais fácil de ler e mais seguro
    @Enumerated(EnumType.STRING)
    private StatusVenda status;

    // UMA venda tem MUITOS itens.
    // mappedBy = "venda": quem guarda a ligação no banco é o campo "venda" do ItemVenda
    // cascade = ALL: salvou/apagou a venda, salva/apaga os itens junto
    // orphanRemoval = true: tirou o item da lista, ele é apagado do banco
    @OneToMany(mappedBy = "venda", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ItemVenda> itens = new ArrayList<>();

    // UMA venda pode ser paga em VÁRIAS partes (ex.: R$ 100 no PIX + R$ 50 em dinheiro)
    @OneToMany(mappedBy = "venda", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Pagamento> pagamentos = new ArrayList<>();

    // em qual turno de caixa a venda foi feita (obrigatório)
    @ManyToOne(optional = false)
    @JoinColumn(name = "caixa_id")
    private Caixa caixa;

    // desconto em R$ sobre a venda inteira (o percentual vira reais na hora de aplicar).
    // vendas antigas, gravadas antes desta coluna existir, ficam com null no banco:
    // por isso o getDesconto() trata null como zero
    @Column(precision = 10, scale = 2)
    private BigDecimal desconto = BigDecimal.ZERO;

    // construtor vazio exigido pelo JPA
    protected Venda() {
    }

    // toda venda nasce aberta, agora, dentro de um caixa ABERTO
    public Venda(Caixa caixa) {
        caixa.garantirAberto();
        this.caixa = caixa;
        this.dataHora = LocalDateTime.now();
        this.status = StatusVenda.ABERTA;
    }

    // passa um produto no caixa.
    // se o produto já está na venda, só aumenta a quantidade (como "bipar" o mesmo arroz duas vezes)
    public ItemVenda adicionarItem(Produto produto, int quantidade) {
        garantirAberta();

        for (ItemVenda item : itens) {
            if (item.getProduto().getCodigo() == produto.getCodigo()) {
                int novaQuantidade = item.getQuantidade() + quantidade;
                verificarEstoque(produto, novaQuantidade);
                item.setQuantidade(novaQuantidade);
                return item;
            }
        }

        verificarEstoque(produto, quantidade);
        ItemVenda novo = new ItemVenda(this, produto, quantidade);
        itens.add(novo);
        return novo;
    }

    // tira uma linha da comanda (o orphanRemoval apaga do banco)
    public void removerItem(Long itemId) {
        garantirAberta();

        ItemVenda item = itens.stream()
                .filter(i -> i.getId().equals(itemId))
                .findFirst()
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Item " + itemId + " não encontrado na venda " + id + "."));

        // com desconto, a venda não pode ficar valendo zero (ou menos) depois de tirar o item
        BigDecimal subtotalSemOItem = getSubtotal().subtract(item.getSubtotal());
        if (getDesconto().signum() > 0 && getDesconto().compareTo(subtotalSemOItem) >= 0) {
            throw new IllegalArgumentException("Sem esse item, o desconto de R$ " + getDesconto()
                    + " ficaria maior que a venda. Remova o desconto antes.");
        }

        itens.remove(item);
    }

    // desconto em reais sobre a venda inteira
    public void aplicarDesconto(BigDecimal valor) {
        garantirAberta();
        if (itens.isEmpty()) {
            throw new IllegalArgumentException("Adicione itens antes de dar desconto.");
        }
        // depois de começar a pagar, mudar o total bagunçaria o que já foi pago (ex.: PIX acima do total)
        if (!pagamentos.isEmpty()) {
            throw new IllegalArgumentException("Remova os pagamentos antes de dar desconto.");
        }
        if (valor.signum() <= 0) {
            throw new IllegalArgumentException("O desconto precisa ser maior que zero.");
        }
        // a venda precisa continuar valendo alguma coisa
        if (valor.compareTo(getSubtotal()) >= 0) {
            throw new IllegalArgumentException("O desconto (R$ " + valor
                    + ") precisa ser menor que o subtotal (R$ " + getSubtotal() + ").");
        }
        this.desconto = valor.setScale(2, RoundingMode.HALF_EVEN);
    }

    // desconto em %: vira reais na hora. Ex.: 10% de R$ 140,00 = R$ 14,00
    public void aplicarDescontoPercentual(BigDecimal percentual) {
        if (percentual.signum() <= 0 || percentual.compareTo(new BigDecimal("100")) >= 0) {
            throw new IllegalArgumentException("O percentual precisa ser maior que 0 e menor que 100.");
        }
        BigDecimal valor = getSubtotal()
                .multiply(percentual)
                .divide(new BigDecimal("100"), 2, RoundingMode.HALF_EVEN);   // 2 casas: centavos
        aplicarDesconto(valor);
    }

    // o operador desistiu do desconto: o total volta ao subtotal
    public void removerDesconto() {
        garantirAberta();
        this.desconto = BigDecimal.ZERO;
    }

    // registra uma parte do pagamento
    public Pagamento adicionarPagamento(FormaPagamento forma, BigDecimal valor) {
        garantirAberta();
        if (itens.isEmpty()) {
            throw new IllegalArgumentException("Adicione itens antes de registrar pagamento.");
        }

        // cartão e PIX não podem passar do que falta: só o dinheiro gera troco
        if (!forma.aceitaTroco() && valor.compareTo(getFaltaPagar()) > 0) {
            throw new IllegalArgumentException("Pagamento em " + forma + " não pode passar do que falta pagar (R$ "
                    + getFaltaPagar() + "). Só dinheiro gera troco.");
        }

        Pagamento pagamento = new Pagamento(this, forma, valor);
        pagamentos.add(pagamento);
        return pagamento;
    }

    // o cliente mudou de ideia sobre como pagar
    public void removerPagamento(Long pagamentoId) {
        garantirAberta();

        boolean removeu = pagamentos.removeIf(p -> p.getId().equals(pagamentoId));
        if (!removeu) {
            throw new RecursoNaoEncontradoException("Pagamento " + pagamentoId + " não encontrado na venda " + id + ".");
        }
    }

    // o cliente pagou: tira os produtos da prateleira e fecha a comanda
    public void finalizar() {
        garantirAberta();
        if (itens.isEmpty()) {
            throw new IllegalArgumentException("A venda " + id + " não tem itens.");
        }

        // o dinheiro precisa cobrir o total
        if (getFaltaPagar().signum() > 0) {
            throw new IllegalArgumentException("Pagamento incompleto: faltam R$ " + getFaltaPagar() + ".");
        }

        // o que passou do total só pode virar troco se veio em dinheiro.
        // (acontece se alguém tirar um item DEPOIS de pagar no cartão)
        BigDecimal excedente = getTotalPago().subtract(getTotal());
        if (excedente.compareTo(getTotalPagoEm(FormaPagamento.DINHEIRO)) > 0) {
            throw new IllegalArgumentException("Pagamento acima do total sem dinheiro para virar troco. "
                    + "Remova e refaça os pagamentos.");
        }

        // 1ª volta: CONFERE todos os itens antes de mexer em qualquer estoque.
        // (se o 3º item não tiver estoque, o 1º e o 2º nem chegam a ser baixados)
        for (ItemVenda item : itens) {
            verificarEstoque(item.getProduto(), item.getQuantidade());
        }

        // 2ª volta: agora sim, BAIXA o estoque de cada um
        for (ItemVenda item : itens) {
            item.getProduto().baixarEstoque(item.getQuantidade());
        }

        status = StatusVenda.FINALIZADA;
        dataHoraFinalizacao = LocalDateTime.now();
    }

    // desistência ou estorno.
    // ABERTA     -> CANCELADA: o estoque nunca foi baixado, então não há nada para devolver
    // FINALIZADA -> CANCELADA: os produtos voltam para a prateleira
    // CANCELADA  -> recusa (senão o estoque seria devolvido duas vezes)
    // dinheiroNaGaveta: quanto há em espécie no caixa agora (vem do service, o mesmo cálculo da sangria)
    public void cancelar(BigDecimal dinheiroNaGaveta) {
        if (status == StatusVenda.CANCELADA) {
            throw new IllegalArgumentException("A venda " + id + " já está CANCELADA.");
        }

        if (status == StatusVenda.FINALIZADA) {
            // o caixa daquele turno já foi conferido e fechado: mexer agora bagunçaria as contas dele.
            // (na Fase 4, um gerente poderá autorizar esse estorno)
            if (!caixa.estaAberto()) {
                throw new IllegalArgumentException("A venda " + id + " é de um caixa já fechado e não pode ser cancelada.");
            }

            // o cliente recebe de volta, em espécie, o que pagou em dinheiro (menos o troco que já levou).
            // se esse dinheiro já foi para o cofre numa sangria, a gaveta não tem como devolver
            BigDecimal dinheiroADevolver = getTotalPagoEm(FormaPagamento.DINHEIRO).subtract(getTroco());
            if (dinheiroADevolver.compareTo(dinheiroNaGaveta) > 0) {
                throw new IllegalArgumentException("Estorno de R$ " + dinheiroADevolver
                        + " em dinheiro, mas a gaveta só tem R$ " + dinheiroNaGaveta
                        + ". Faça um suprimento antes de cancelar.");
            }

            for (ItemVenda item : itens) {
                item.getProduto().devolverEstoque(item.getQuantidade());
            }
        }

        status = StatusVenda.CANCELADA;
        dataHoraCancelamento = LocalDateTime.now();
    }

    // só dá para mexer numa venda que ainda está aberta
    private void garantirAberta() {
        if (status != StatusVenda.ABERTA) {
            throw new IllegalArgumentException("A venda " + id + " está " + status + " e não pode ser alterada.");
        }
    }

    // aqui só CONFERE se tem estoque; a baixa de verdade acontece ao finalizar a venda
    private void verificarEstoque(Produto produto, int quantidadeDesejada) {
        if (quantidadeDesejada > produto.getEstoque()) {
            throw new EstoqueInsuficienteException("Estoque insuficiente de " + produto.getNome()
                    + ". Disponível: " + produto.getEstoque());
        }
    }

    // soma dos subtotais dos itens, ANTES do desconto (calculado na hora, não fica no banco)
    public BigDecimal getSubtotal() {
        BigDecimal soma = BigDecimal.ZERO;
        for (ItemVenda item : itens) {
            soma = soma.add(item.getSubtotal());
        }
        return soma;
    }

    // o que o cliente paga: subtotal - desconto.
    // pagamento, troco e resumo do caixa usam este valor, então já enxergam o desconto
    public BigDecimal getTotal() {
        return getSubtotal().subtract(getDesconto());
    }

    public BigDecimal getDesconto() {
        return desconto == null ? BigDecimal.ZERO : desconto;
    }

    // soma de todos os pagamentos
    public BigDecimal getTotalPago() {
        BigDecimal soma = BigDecimal.ZERO;
        for (Pagamento pagamento : pagamentos) {
            soma = soma.add(pagamento.getValor());
        }
        return soma;
    }

    // soma só dos pagamentos de uma forma (ex.: quanto entrou em dinheiro)
    public BigDecimal getTotalPagoEm(FormaPagamento forma) {
        BigDecimal soma = BigDecimal.ZERO;
        for (Pagamento pagamento : pagamentos) {
            if (pagamento.getForma() == forma) {
                soma = soma.add(pagamento.getValor());
            }
        }
        return soma;
    }

    // quanto ainda falta; nunca negativo (max com zero).
    // setScale(2): sempre com centavos, para mostrar "0.00" e não "0"
    public BigDecimal getFaltaPagar() {
        return getTotal().subtract(getTotalPago()).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_EVEN);
    }

    // quanto devolver ao cliente; nunca negativo
    public BigDecimal getTroco() {
        return getTotalPago().subtract(getTotal()).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_EVEN);
    }

    public List<Pagamento> getPagamentos() {
        return pagamentos;
    }

    public Caixa getCaixa() {
        return caixa;
    }

    public Long getId() {
        return id;
    }

    public LocalDateTime getDataHora() {
        return dataHora;
    }

    public LocalDateTime getDataHoraFinalizacao() {
        return dataHoraFinalizacao;
    }

    public LocalDateTime getDataHoraCancelamento() {
        return dataHoraCancelamento;
    }

    public StatusVenda getStatus() {
        return status;
    }

    public void setStatus(StatusVenda status) {
        this.status = status;
    }

    public List<ItemVenda> getItens() {
        return itens;
    }
}
