package br.com.igor.loja_api.modelo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

// regras de estoque do próprio Produto, com JUnit puro
class ProdutoEstoqueTest {

    private Produto arroz;

    @BeforeEach
    void prepararCenario() {
        arroz = new Alimento(3, "Arroz 5kg", new BigDecimal("30.00"), 50, "31/12/2026");
    }

    @Test
    @DisplayName("entrada soma no estoque")
    void entradaSoma() {
        arroz.adicionarEstoque(10);

        assertEquals(60, arroz.getEstoque());
    }

    @Test
    @DisplayName("entrada de zero ou negativa é recusada")
    void entradaInvalida() {
        assertThrows(IllegalArgumentException.class, () -> arroz.adicionarEstoque(0));
        assertThrows(IllegalArgumentException.class, () -> arroz.adicionarEstoque(-3));
        assertEquals(50, arroz.getEstoque());
    }

    @Test
    @DisplayName("ajuste para menos: devolve a diferença negativa")
    void ajusteParaMenos() {
        int diferenca = arroz.ajustarEstoque(47);   // contaram 47, o sistema achava 50

        assertEquals(-3, diferenca);
        assertEquals(47, arroz.getEstoque());
    }

    @Test
    @DisplayName("ajuste para mais: devolve a diferença positiva")
    void ajusteParaMais() {
        assertEquals(2, arroz.ajustarEstoque(52));
        assertEquals(52, arroz.getEstoque());
    }

    @Test
    @DisplayName("ajuste para zero é permitido (o produto acabou de verdade)")
    void ajusteParaZero() {
        assertEquals(-50, arroz.ajustarEstoque(0));
    }

    @Test
    @DisplayName("ajuste negativo ou igual ao estoque atual é recusado")
    void ajusteInvalido() {
        assertThrows(IllegalArgumentException.class, () -> arroz.ajustarEstoque(-1));
        assertThrows(IllegalArgumentException.class, () -> arroz.ajustarEstoque(50));   // nada mudaria
    }

    @Test
    @DisplayName("a movimentação calcula o estoque anterior a partir do atual")
    void movimentacaoGuardaAntesEDepois() {
        arroz.adicionarEstoque(10);   // 50 -> 60

        MovimentacaoEstoque m = new MovimentacaoEstoque(arroz, TipoMovimentacaoEstoque.ENTRADA, 10, "NF 1", null);

        assertEquals(50, m.getEstoqueAnterior());
        assertEquals(60, m.getEstoqueNovo());
    }
}
