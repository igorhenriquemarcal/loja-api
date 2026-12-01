package br.com.igor.loja_api.repositorio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import br.com.igor.loja_api.modelo.Alimento;
import br.com.igor.loja_api.modelo.Caixa;
import br.com.igor.loja_api.modelo.FormaPagamento;
import br.com.igor.loja_api.modelo.MovimentacaoEstoque;
import br.com.igor.loja_api.modelo.Produto;
import br.com.igor.loja_api.modelo.StatusVenda;
import br.com.igor.loja_api.modelo.TipoMovimentacaoEstoque;
import br.com.igor.loja_api.modelo.Venda;

// paginação e filtros opcionais, testados no banco H2 em memória
@DataJpaTest
class PaginacaoRepositoryTest {

    @Autowired
    private VendaRepository vendaRepository;

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private CaixaRepository caixaRepository;

    @Autowired
    private MovimentacaoEstoqueRepository movimentacaoRepository;

    private Produto arroz;
    private Caixa caixaA;
    private Caixa caixaB;

    // 20 por página, mais recente primeiro (como o controller faz)
    private final Pageable vinteMaisRecentes = PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "dataHora"));

    @BeforeEach
    void prepararBanco() {
        arroz = produtoRepository.save(new Alimento(3, "Arroz 5kg", new BigDecimal("30.00"), 50, "31/12/2026"));
        caixaA = caixaRepository.save(new Caixa(1, "Ana", new BigDecimal("100.00")));
        caixaB = caixaRepository.save(new Caixa(2, "Bia", new BigDecimal("100.00")));

        // caixa A: uma finalizada, uma cancelada e uma aberta
        vendaRepository.save(vendaFinalizada(caixaA));
        Venda cancelada = new Venda(caixaA);
        cancelada.adicionarItem(arroz, 1);
        cancelada.cancelar(BigDecimal.ZERO);
        vendaRepository.save(cancelada);
        Venda aberta = new Venda(caixaA);
        aberta.adicionarItem(arroz, 1);
        vendaRepository.save(aberta);

        // caixa B: duas finalizadas
        vendaRepository.save(vendaFinalizada(caixaB));
        vendaRepository.save(vendaFinalizada(caixaB));
    }

    private Venda vendaFinalizada(Caixa caixa) {
        Venda venda = new Venda(caixa);
        venda.adicionarItem(arroz, 1);
        venda.adicionarPagamento(FormaPagamento.PIX, new BigDecimal("30.00"));
        venda.finalizar();
        return venda;
    }

    @Test
    @DisplayName("sem filtros: todas as vendas, divididas em páginas de 2")
    void semFiltrosEmPaginas() {
        Page<Venda> primeira = vendaRepository.pesquisar(null, null, null, null, PageRequest.of(0, 2));
        Page<Venda> ultima = vendaRepository.pesquisar(null, null, null, null, PageRequest.of(2, 2));

        assertEquals(5, primeira.getTotalElements());   // o COUNT que o Spring fez sozinho
        assertEquals(3, primeira.getTotalPages());      // 2 + 2 + 1
        assertEquals(2, primeira.getContent().size());
        assertEquals(1, ultima.getContent().size());    // a última página só tem o que sobrou
        assertTrue(ultima.isLast());
    }

    @Test
    @DisplayName("filtro por caixa")
    void filtroPorCaixa() {
        assertEquals(3, vendaRepository.pesquisar(caixaA.getId(), null, null, null, vinteMaisRecentes)
                .getTotalElements());
    }

    @Test
    @DisplayName("filtro por status")
    void filtroPorStatus() {
        Page<Venda> finalizadas = vendaRepository.pesquisar(null, StatusVenda.FINALIZADA, null, null, vinteMaisRecentes);

        assertEquals(3, finalizadas.getTotalElements());
        assertTrue(finalizadas.getContent().stream().allMatch(v -> v.getStatus() == StatusVenda.FINALIZADA));
    }

    @Test
    @DisplayName("filtros juntos: caixa B + CANCELADA não tem nenhuma")
    void filtrosJuntos() {
        assertEquals(2, vendaRepository.pesquisar(caixaB.getId(), StatusVenda.FINALIZADA, null, null,
                vinteMaisRecentes).getTotalElements());
        assertEquals(0, vendaRepository.pesquisar(caixaB.getId(), StatusVenda.CANCELADA, null, null,
                vinteMaisRecentes).getTotalElements());
    }

    @Test
    @DisplayName("filtro por data: hoje tem todas, amanhã nenhuma")
    void filtroPorData() {
        LocalDateTime hoje = LocalDate.now().atStartOfDay();
        LocalDateTime amanha = hoje.plusDays(1);

        assertEquals(5, vendaRepository.pesquisar(null, null, hoje, amanha, vinteMaisRecentes).getTotalElements());
        assertEquals(0, vendaRepository.pesquisar(null, null, amanha, null, vinteMaisRecentes).getTotalElements());
    }

    @Test
    @DisplayName("histórico do estoque paginado: mais novo primeiro")
    void historicoPaginado() {
        for (int i = 1; i <= 3; i++) {
            arroz.adicionarEstoque(i);
            movimentacaoRepository.save(new MovimentacaoEstoque(arroz, TipoMovimentacaoEstoque.ENTRADA, i, "NF " + i, null));
        }
        Pageable doisMaisNovos = PageRequest.of(0, 2, Sort.by(Sort.Direction.DESC, "dataHora", "id"));

        Page<MovimentacaoEstoque> pagina = movimentacaoRepository.findByProdutoCodigo(3, doisMaisNovos);

        assertEquals(3, pagina.getTotalElements());
        assertEquals(2, pagina.getContent().size());
        assertEquals("NF 3", pagina.getContent().get(0).getMotivo());   // a última lançada vem primeiro
    }
}
