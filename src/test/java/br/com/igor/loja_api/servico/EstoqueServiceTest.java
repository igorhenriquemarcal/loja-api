package br.com.igor.loja_api.servico;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import br.com.igor.loja_api.dto.AjusteEstoqueRequest;
import br.com.igor.loja_api.dto.EntradaEstoqueRequest;
import br.com.igor.loja_api.dto.MovimentacaoEstoqueResponse;
import br.com.igor.loja_api.excecao.RecursoNaoEncontradoException;
import br.com.igor.loja_api.modelo.Alimento;
import br.com.igor.loja_api.modelo.Caixa;
import br.com.igor.loja_api.modelo.FormaPagamento;
import br.com.igor.loja_api.modelo.MovimentacaoEstoque;
import br.com.igor.loja_api.modelo.Produto;
import br.com.igor.loja_api.modelo.Roupa;
import br.com.igor.loja_api.modelo.TipoMovimentacaoEstoque;
import br.com.igor.loja_api.modelo.Venda;
import br.com.igor.loja_api.repositorio.MovimentacaoEstoqueRepository;
import br.com.igor.loja_api.repositorio.ProdutoRepository;

@ExtendWith(MockitoExtension.class)
class EstoqueServiceTest {

    @Mock
    private ProdutoRepository produtoRepository;

    @Mock
    private MovimentacaoEstoqueRepository movimentacaoRepository;

    @InjectMocks
    private EstoqueService estoqueService;

    private Produto arroz;

    @BeforeEach
    void prepararCenario() {
        arroz = new Alimento(3, "Arroz 5kg", new BigDecimal("30.00"), 50, "31/12/2026");
    }

    // o repositório de mentira devolve a mesma movimentação que recebeu (como o save de verdade faz)
    private void saveDevolveOQueRecebeu() {
        when(movimentacaoRepository.save(any())).thenAnswer(chamada -> chamada.getArgument(0));
    }

    @Test
    @DisplayName("entrada: soma no estoque e grava a movimentação com antes e depois")
    void entrada() {
        when(produtoRepository.findById(3)).thenReturn(Optional.of(arroz));
        saveDevolveOQueRecebeu();

        MovimentacaoEstoqueResponse resposta = estoqueService.darEntrada(3,
                new EntradaEstoqueRequest(10, "  NF 1234  "));

        assertEquals(60, arroz.getEstoque());
        assertEquals(TipoMovimentacaoEstoque.ENTRADA, resposta.tipo());
        assertEquals(10, resposta.quantidade());
        assertEquals(50, resposta.estoqueAnterior());
        assertEquals(60, resposta.estoqueNovo());
        assertEquals("NF 1234", resposta.motivo());   // sem os espaços (trim)
    }

    @Test
    @DisplayName("ajuste para menos: grava a diferença negativa")
    void ajusteParaMenos() {
        when(produtoRepository.findById(3)).thenReturn(Optional.of(arroz));
        saveDevolveOQueRecebeu();

        MovimentacaoEstoqueResponse resposta = estoqueService.ajustar(3,
                new AjusteEstoqueRequest(47, "2 pacotes rasgados e 1 sumiu"));

        assertEquals(TipoMovimentacaoEstoque.AJUSTE, resposta.tipo());
        assertEquals(-3, resposta.quantidade());
        assertEquals(50, resposta.estoqueAnterior());
        assertEquals(47, resposta.estoqueNovo());
    }

    @Test
    @DisplayName("ajuste recusado pelo Produto não grava movimentação")
    void ajusteRecusadoNaoGrava() {
        when(produtoRepository.findById(3)).thenReturn(Optional.of(arroz));

        assertThrows(IllegalArgumentException.class,
                () -> estoqueService.ajustar(3, new AjusteEstoqueRequest(50, "nada mudou")));
        verify(movimentacaoRepository, never()).save(any());
    }

    @Test
    @DisplayName("entrada em produto que não existe dá 404")
    void produtoInexistente() {
        when(produtoRepository.findById(99)).thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class,
                () -> estoqueService.darEntrada(99, new EntradaEstoqueRequest(1, "x")));
    }

    @Test
    @DisplayName("venda finalizada: uma movimentação VENDA (negativa) para cada item")
    void registrarVenda() {
        Produto camiseta = new Roupa(2, "Camiseta", new BigDecimal("80.00"), 20, "M");
        Venda venda = new Venda(new Caixa(1, "Ana", new BigDecimal("100.00")));
        venda.adicionarItem(arroz, 2);
        venda.adicionarItem(camiseta, 1);
        venda.adicionarPagamento(FormaPagamento.PIX, new BigDecimal("140.00"));
        venda.finalizar();   // arroz 48, camiseta 19

        estoqueService.registrarVenda(venda);

        // ArgumentCaptor = um "gravador": guarda o que o service MANDOU para o save,
        // para a gente olhar depois com getAllValues()
        ArgumentCaptor<MovimentacaoEstoque> gravador = ArgumentCaptor.forClass(MovimentacaoEstoque.class);
        verify(movimentacaoRepository, times(2)).save(gravador.capture());
        List<MovimentacaoEstoque> gravadas = gravador.getAllValues();

        MovimentacaoEstoque doArroz = gravadas.get(0);
        assertEquals(TipoMovimentacaoEstoque.VENDA, doArroz.getTipo());
        assertEquals(-2, doArroz.getQuantidade());
        assertEquals(50, doArroz.getEstoqueAnterior());
        assertEquals(48, doArroz.getEstoqueNovo());

        MovimentacaoEstoque daCamiseta = gravadas.get(1);
        assertEquals(-1, daCamiseta.getQuantidade());
        assertEquals(19, daCamiseta.getEstoqueNovo());
    }

    @Test
    @DisplayName("estorno: movimentação ESTORNO_VENDA positiva")
    void registrarEstorno() {
        Venda venda = new Venda(new Caixa(1, "Ana", new BigDecimal("100.00")));
        venda.adicionarItem(arroz, 2);
        venda.adicionarPagamento(FormaPagamento.PIX, new BigDecimal("60.00"));
        venda.finalizar();                    // 48
        venda.cancelar(BigDecimal.ZERO);      // volta para 50 (pagou no PIX: não precisa de dinheiro na gaveta)

        estoqueService.registrarEstorno(venda);

        ArgumentCaptor<MovimentacaoEstoque> gravador = ArgumentCaptor.forClass(MovimentacaoEstoque.class);
        verify(movimentacaoRepository).save(gravador.capture());
        assertEquals(TipoMovimentacaoEstoque.ESTORNO_VENDA, gravador.getValue().getTipo());
        assertEquals(2, gravador.getValue().getQuantidade());
        assertEquals(48, gravador.getValue().getEstoqueAnterior());
        assertEquals(50, gravador.getValue().getEstoqueNovo());
    }

    @Test
    @DisplayName("estoque inicial: só registra se o produto chegou com estoque")
    void estoqueInicial() {
        Produto semEstoque = new Roupa(9, "Boné", new BigDecimal("40.00"), 0, "U");

        estoqueService.registrarEstoqueInicial(semEstoque);
        verify(movimentacaoRepository, never()).save(any());

        estoqueService.registrarEstoqueInicial(arroz);
        verify(movimentacaoRepository).save(any());
    }
}
