package br.com.igor.loja_api.modelo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

// regras do desconto na própria Venda, com JUnit puro (sem banco, sem Mockito)
class VendaDescontoTest {

    private Venda venda;
    private ItemVenda itemArroz;
    private ItemVenda itemCamiseta;

    @BeforeEach
    void prepararCenario() {
        Produto arroz = new Alimento(3, "Arroz 5kg", new BigDecimal("30.00"), 50, "31/12/2026");
        Produto camiseta = new Roupa(2, "Camiseta", new BigDecimal("80.00"), 20, "M");

        venda = new Venda(new Caixa(1, "Ana", new BigDecimal("100.00")));
        itemArroz = venda.adicionarItem(arroz, 2);         // 60,00
        itemCamiseta = venda.adicionarItem(camiseta, 1);   // 80,00  -> subtotal 140,00

        // sem banco, ninguém dá id aos itens. O ReflectionTestUtils (do Spring) preenche
        // o campo privado "id" só para o teste, como o banco faria
        ReflectionTestUtils.setField(itemArroz, "id", 1L);
        ReflectionTestUtils.setField(itemCamiseta, "id", 2L);
    }

    private BigDecimal valor(String texto) {
        return new BigDecimal(texto);
    }

    @Test
    @DisplayName("desconto em R$: total = subtotal - desconto")
    void descontoEmReais() {
        venda.aplicarDesconto(valor("20"));

        assertEquals(valor("140.00"), venda.getSubtotal());
        assertEquals(valor("20.00"), venda.getDesconto());
        assertEquals(valor("120.00"), venda.getTotal());
        assertEquals(valor("120.00"), venda.getFaltaPagar());
    }

    @Test
    @DisplayName("desconto em %: 10% de 140,00 vira 14,00")
    void descontoPercentual() {
        venda.aplicarDescontoPercentual(valor("10"));

        assertEquals(valor("14.00"), venda.getDesconto());
        assertEquals(valor("126.00"), venda.getTotal());
    }

    @Test
    @DisplayName("desconto em %: arredonda para centavos (33,33% de 140,00 = 46,66)")
    void descontoPercentualArredonda() {
        venda.aplicarDescontoPercentual(valor("33.33"));   // 46,662 -> 46,66

        assertEquals(valor("46.66"), venda.getDesconto());
    }

    @Test
    @DisplayName("desconto igual ao subtotal é recusado: a venda não pode sair de graça")
    void descontoIgualAoSubtotal() {
        assertThrows(IllegalArgumentException.class, () -> venda.aplicarDesconto(valor("140.00")));
        assertThrows(IllegalArgumentException.class, () -> venda.aplicarDescontoPercentual(valor("100")));
        assertEquals(valor("140.00"), venda.getTotal());   // nada mudou
    }

    @Test
    @DisplayName("desconto zero ou negativo é recusado")
    void descontoZeroOuNegativo() {
        assertThrows(IllegalArgumentException.class, () -> venda.aplicarDesconto(valor("0")));
        assertThrows(IllegalArgumentException.class, () -> venda.aplicarDesconto(valor("-5")));
    }

    @Test
    @DisplayName("desconto depois de começar a pagar é recusado")
    void descontoDepoisDoPagamento() {
        venda.adicionarPagamento(FormaPagamento.PIX, valor("140.00"));

        // se aceitasse, o PIX de 140 ficaria acima do novo total, e PIX não gera troco
        assertThrows(IllegalArgumentException.class, () -> venda.aplicarDesconto(valor("10")));
    }

    @Test
    @DisplayName("desconto numa venda sem itens é recusado")
    void descontoSemItens() {
        Venda vazia = new Venda(new Caixa(1, "Ana", new BigDecimal("100.00")));

        assertThrows(IllegalArgumentException.class, () -> vazia.aplicarDesconto(valor("10")));
    }

    @Test
    @DisplayName("remover o desconto volta o total ao subtotal")
    void removerDesconto() {
        venda.aplicarDesconto(valor("20"));
        venda.removerDesconto();

        assertEquals(valor("0"), venda.getDesconto());
        assertEquals(valor("140.00"), venda.getTotal());
    }

    @Test
    @DisplayName("aplicar de novo troca o desconto anterior (não soma)")
    void aplicarDeNovoTroca() {
        venda.aplicarDesconto(valor("20"));
        venda.aplicarDesconto(valor("5"));

        assertEquals(valor("5.00"), venda.getDesconto());
    }

    @Test
    @DisplayName("remover item que deixaria o desconto maior que a venda é recusado")
    void removerItemComDescontoGrande() {
        venda.aplicarDesconto(valor("70"));

        // sem a camiseta sobram 60,00, menos que os 70,00 de desconto
        assertThrows(IllegalArgumentException.class, () -> venda.removerItem(2L));

        // sem o arroz sobram 80,00, ainda maior que o desconto: pode
        venda.removerItem(1L);
        assertEquals(valor("10.00"), venda.getTotal());
    }

    @Test
    @DisplayName("troco é calculado sobre o total com desconto")
    void trocoComDesconto() {
        venda.aplicarDesconto(valor("20"));                          // total 120,00
        venda.adicionarPagamento(FormaPagamento.DINHEIRO, valor("150.00"));
        venda.finalizar();

        assertEquals(valor("30.00"), venda.getTroco());
        assertEquals(StatusVenda.FINALIZADA, venda.getStatus());
    }

    @Test
    @DisplayName("venda finalizada não aceita desconto nem remoção de desconto")
    void vendaFinalizadaTravaDesconto() {
        venda.adicionarPagamento(FormaPagamento.DINHEIRO, valor("140.00"));
        venda.finalizar();

        assertThrows(IllegalArgumentException.class, () -> venda.aplicarDesconto(valor("10")));
        assertThrows(IllegalArgumentException.class, () -> venda.removerDesconto());
    }
}
