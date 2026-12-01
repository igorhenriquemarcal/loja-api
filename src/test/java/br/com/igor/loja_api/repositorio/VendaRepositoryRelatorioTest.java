package br.com.igor.loja_api.repositorio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import br.com.igor.loja_api.dto.ProdutoMaisVendidoResponse;
import br.com.igor.loja_api.modelo.Alimento;
import br.com.igor.loja_api.modelo.Caixa;
import br.com.igor.loja_api.modelo.Eletronico;
import br.com.igor.loja_api.modelo.FormaPagamento;
import br.com.igor.loja_api.modelo.Produto;
import br.com.igor.loja_api.modelo.Roupa;
import br.com.igor.loja_api.modelo.Venda;

// @DataJpaTest: sobe SÓ a parte de banco do Spring (entidades + repositórios), sem controllers nem services,
// num H2 NOVINHO EM MEMÓRIA (não é o seu ./data/lojadb!). Cada teste roda numa transação
// que é desfeita no fim: o próximo teste começa com o banco vazio de novo.
// aqui NÃO tem Mockito: o objetivo é justamente conferir o SQL de verdade.
@DataJpaTest
class VendaRepositoryRelatorioTest {

    @Autowired
    private VendaRepository vendaRepository;

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private CaixaRepository caixaRepository;

    private Produto arroz;
    private Produto camiseta;
    private Produto fone;
    private Caixa caixa;

    private final LocalDate hoje = LocalDate.now();
    private final LocalDate ontem = hoje.minusDays(1);

    @BeforeEach
    void prepararBanco() {
        arroz = produtoRepository.save(new Alimento(3, "Arroz 5kg", new BigDecimal("30.00"), 50, "31/12/2026"));
        camiseta = produtoRepository.save(new Roupa(2, "Camiseta", new BigDecimal("80.00"), 20, "M"));
        fone = produtoRepository.save(new Eletronico(1, "Fone", new BigDecimal("200.00"), 5, 12));
        caixa = caixaRepository.save(new Caixa(1, "Ana", new BigDecimal("100.00")));

        // HOJE: 2 arroz + 1 camiseta = 140,00, com 14,00 de desconto
        Venda comDesconto = new Venda(caixa);
        comDesconto.adicionarItem(arroz, 2);
        comDesconto.adicionarItem(camiseta, 1);
        comDesconto.aplicarDesconto(new BigDecimal("14.00"));
        comDesconto.adicionarPagamento(FormaPagamento.PIX, new BigDecimal("126.00"));
        comDesconto.finalizar();
        vendaRepository.save(comDesconto);

        // HOJE: 3 arroz = 90,00
        Venda soArroz = new Venda(caixa);
        soArroz.adicionarItem(arroz, 3);
        soArroz.adicionarPagamento(FormaPagamento.DINHEIRO, new BigDecimal("100.00"));
        soArroz.finalizar();
        vendaRepository.save(soArroz);

        // ONTEM, no último segundo do dia: 1 fone = 200,00
        Venda deOntem = new Venda(caixa);
        deOntem.adicionarItem(fone, 1);
        deOntem.adicionarPagamento(FormaPagamento.PIX, new BigDecimal("200.00"));
        deOntem.finalizar();
        // a Venda sempre usa "agora"; para fingir que foi ontem, mexemos no campo privado (só em teste!)
        ReflectionTestUtils.setField(deOntem, "dataHoraFinalizacao", ontem.atTime(23, 59, 59));
        vendaRepository.save(deOntem);

        // HOJE, mas CANCELADA: 5 camisetas -> não pode entrar no relatório
        Venda cancelada = new Venda(caixa);
        cancelada.adicionarItem(camiseta, 5);
        cancelada.adicionarPagamento(FormaPagamento.PIX, new BigDecimal("400.00"));
        cancelada.finalizar();
        cancelada.cancelar(BigDecimal.ZERO);
        vendaRepository.save(cancelada);

        // ABERTA (ainda no caixa): 1 fone -> também não entra
        Venda aberta = new Venda(caixa);
        aberta.adicionarItem(fone, 1);
        vendaRepository.save(aberta);
    }

    // dinheiro: compareTo ignora "200" x "200.00" (o equals não ignora)
    private void assertValor(String esperado, BigDecimal atual) {
        assertEquals(0, new BigDecimal(esperado).compareTo(atual), "esperado " + esperado + " mas veio " + atual);
    }

    private LocalDateTime inicioDe(LocalDate dia) {
        return dia.atStartOfDay();
    }

    private LocalDateTime depoisDe(LocalDate dia) {
        return dia.plusDays(1).atStartOfDay();
    }

    @Test
    @DisplayName("vendas por dia: uma linha por dia, só FINALIZADAS, desconto contado uma vez por venda")
    void vendasPorDia() {
        List<VendasPorDiaLinha> linhas = vendaRepository.vendasPorDia(inicioDe(ontem), depoisDe(hoje));

        assertEquals(2, linhas.size());

        VendasPorDiaLinha linhaOntem = linhas.get(0);   // ORDER BY dia: ontem vem primeiro
        assertEquals(ontem, linhaOntem.getDia());
        assertEquals(1, linhaOntem.getQuantidade());
        assertValor("200.00", linhaOntem.getSubtotal());
        assertValor("0", linhaOntem.getDescontos());

        VendasPorDiaLinha linhaHoje = linhas.get(1);
        assertEquals(hoje, linhaHoje.getDia());
        assertEquals(2, linhaHoje.getQuantidade());          // a cancelada e a aberta ficaram de fora
        assertValor("230.00", linhaHoje.getSubtotal());     // 140 + 90
        assertValor("14.00", linhaHoje.getDescontos());     // 14 uma vez só, mesmo a venda tendo 2 itens
    }

    @Test
    @DisplayName("vendas por dia: a venda de 23:59:59 de ontem não entra no relatório de hoje")
    void limiteDoPeriodo() {
        List<VendasPorDiaLinha> linhas = vendaRepository.vendasPorDia(inicioDe(hoje), depoisDe(hoje));

        assertEquals(1, linhas.size());
        assertEquals(hoje, linhas.get(0).getDia());
    }

    @Test
    @DisplayName("período sem vendas devolve lista vazia")
    void periodoSemVendas() {
        LocalDate anoPassado = hoje.minusYears(1);

        assertTrue(vendaRepository.vendasPorDia(inicioDe(anoPassado), depoisDe(anoPassado)).isEmpty());
    }

    @Test
    @DisplayName("mais vendidos: soma quantidade e valor por produto, do maior para o menor")
    void produtosMaisVendidos() {
        List<ProdutoMaisVendidoResponse> ranking = vendaRepository.produtosMaisVendidos(
                inicioDe(hoje), depoisDe(hoje), PageRequest.of(0, 10));

        assertEquals(2, ranking.size());   // o fone só vendeu ontem (e o de hoje está numa venda aberta)

        assertEquals("Arroz 5kg", ranking.get(0).nome());
        assertEquals(5, ranking.get(0).quantidadeVendida());   // 2 + 3
        assertValor("150.00", ranking.get(0).valorVendido());

        assertEquals("Camiseta", ranking.get(1).nome());
        assertEquals(1, ranking.get(1).quantidadeVendida());   // as 5 da venda cancelada não contam
        assertValor("80.00", ranking.get(1).valorVendido());
    }

    @Test
    @DisplayName("mais vendidos: o limite corta o ranking")
    void limiteDoRanking() {
        List<ProdutoMaisVendidoResponse> ranking = vendaRepository.produtosMaisVendidos(
                inicioDe(ontem), depoisDe(hoje), PageRequest.of(0, 1));

        assertEquals(1, ranking.size());
        assertEquals("Arroz 5kg", ranking.get(0).nome());
    }
}
