package br.com.igor.loja_api.modelo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

// teste de UNIDADE da própria Venda, com JUnit puro.
// aqui NÃO precisa de Mockito: a Venda não usa repositório nenhum, é só Java.
// (Mockito só entra quando a classe testada depende de algo "de fora", como o banco)
class VendaPagamentoTest {

    private Produto arroz;
    private Produto camiseta;
    private Venda venda;

    @BeforeEach
    void prepararCenario() {
        arroz = new Alimento(3, "Arroz 5kg", new BigDecimal("30.00"), 50, "31/12/2026");
        camiseta = new Roupa(2, "Camiseta", new BigDecimal("80.00"), 20, "M");

        venda = new Venda(caixaAberto());
        venda.adicionarItem(arroz, 2);      // 60,00
        venda.adicionarItem(camiseta, 1);   // 80,00  -> total 140,00
    }

    // toda venda precisa nascer num caixa aberto
    private Caixa caixaAberto() {
        return new Caixa(1, "Ana", new BigDecimal("100.00"));
    }

    // atalho para escrever dinheiro nos testes: valor("10.00")
    private BigDecimal valor(String texto) {
        return new BigDecimal(texto);
    }

    @Test
    @DisplayName("dinheiro acima do total gera troco")
    void dinheiroGeraTroco() {
        venda.adicionarPagamento(FormaPagamento.DINHEIRO, valor("200.00"));

        assertEquals(valor("200.00"), venda.getTotalPago());
        assertEquals(valor("0.00"), venda.getFaltaPagar());
        assertEquals(valor("60.00"), venda.getTroco());
    }

    @Test
    @DisplayName("pagamento dividido: PIX + dinheiro, com troco só sobre o dinheiro")
    void pagamentoDividido() {
        venda.adicionarPagamento(FormaPagamento.PIX, valor("100.00"));
        assertEquals(valor("40.00"), venda.getFaltaPagar());

        venda.adicionarPagamento(FormaPagamento.DINHEIRO, valor("50.00"));

        assertEquals(valor("0.00"), venda.getFaltaPagar());
        assertEquals(valor("10.00"), venda.getTroco());
    }

    @Test
    @DisplayName("cartão não pode passar do que falta pagar")
    void cartaoNaoGeraTroco() {
        IllegalArgumentException erro = assertThrows(IllegalArgumentException.class,
                () -> venda.adicionarPagamento(FormaPagamento.CARTAO_CREDITO, valor("150.00")));

        assertTrue(erro.getMessage().contains("Só dinheiro gera troco"));
        assertTrue(venda.getPagamentos().isEmpty());   // não registrou nada
    }

    @Test
    @DisplayName("finalizar com pagamento incompleto é recusado e o estoque não muda")
    void finalizarSemPagarTudo() {
        venda.adicionarPagamento(FormaPagamento.PIX, valor("100.00"));

        IllegalArgumentException erro = assertThrows(IllegalArgumentException.class, venda::finalizar);

        assertEquals("Pagamento incompleto: faltam R$ 40.00.", erro.getMessage());
        assertEquals(StatusVenda.ABERTA, venda.getStatus());
        assertEquals(50, arroz.getEstoque());
    }

    @Test
    @DisplayName("finalizar com pagamento exato funciona e o troco é zero")
    void finalizarComPagamentoExato() {
        venda.adicionarPagamento(FormaPagamento.CARTAO_DEBITO, valor("140.00"));

        venda.finalizar();

        assertEquals(StatusVenda.FINALIZADA, venda.getStatus());
        assertEquals(valor("0.00"), venda.getTroco());
    }

    @Test
    @DisplayName("não dá para pagar uma venda sem itens")
    void pagarVendaVazia() {
        Venda vazia = new Venda(caixaAberto());

        assertThrows(IllegalArgumentException.class,
                () -> vazia.adicionarPagamento(FormaPagamento.DINHEIRO, valor("10.00")));
    }

    @Test
    @DisplayName("tirar item depois de pagar no cartão: finalizar é recusado (não existe troco de cartão)")
    void excedenteSemDinheiro() {
        venda.adicionarPagamento(FormaPagamento.CARTAO_CREDITO, valor("140.00"));

        // o cliente desistiu da camiseta DEPOIS de passar o cartão: agora o total é 60,00.
        // (sem banco, os itens não têm id; por isso tiramos direto da lista, posição 1 = camiseta)
        venda.getItens().remove(1);

        assertThrows(IllegalArgumentException.class, venda::finalizar);
        assertEquals(StatusVenda.ABERTA, venda.getStatus());
    }
}
