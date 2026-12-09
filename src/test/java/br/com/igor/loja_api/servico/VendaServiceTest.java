package br.com.igor.loja_api.servico;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import br.com.igor.loja_api.dto.PaginaResponse;
import br.com.igor.loja_api.dto.VendaResumoResponse;
import br.com.igor.loja_api.dto.VendaResponse;
import br.com.igor.loja_api.excecao.RecursoNaoEncontradoException;
import br.com.igor.loja_api.excecao.SemPermissaoException;
import br.com.igor.loja_api.dto.AbrirVendaRequest;
import br.com.igor.loja_api.dto.DescontoRequest;
import br.com.igor.loja_api.modelo.Alimento;
import br.com.igor.loja_api.modelo.Caixa;
import br.com.igor.loja_api.modelo.EstoqueInsuficienteException;
import br.com.igor.loja_api.modelo.FormaPagamento;
import br.com.igor.loja_api.modelo.Produto;
import br.com.igor.loja_api.modelo.Roupa;
import br.com.igor.loja_api.modelo.StatusVenda;
import br.com.igor.loja_api.modelo.Venda;
import br.com.igor.loja_api.repositorio.CaixaRepository;
import br.com.igor.loja_api.repositorio.ProdutoRepository;
import br.com.igor.loja_api.repositorio.VendaRepository;

// teste de UNIDADE: testa só a "cozinha" (VendaService), sem Spring e sem banco.
// MockitoExtension liga o Mockito neste teste
@ExtendWith(MockitoExtension.class)
class VendaServiceTest {

    // @Mock = uma "despensa de mentira": não tem banco nenhum atrás,
    // só responde o que a gente combinar com when(...).thenReturn(...)
    @Mock
    private VendaRepository vendaRepository;

    @Mock
    private ProdutoRepository produtoRepository;

    @Mock
    private CaixaRepository caixaRepository;

    // dá para "mockar" um service também: aqui ele só responde quanto dinheiro tem na gaveta
    @Mock
    private CaixaService caixaService;

    // o histórico do estoque: aqui só conferimos SE o VendaService pediu para anotar
    // (o que ele anota é testado no EstoqueServiceTest)
    @Mock
    private EstoqueService estoqueService;

    // @InjectMocks = cria o VendaService DE VERDADE, entregando os mocks acima no construtor
    @InjectMocks
    private VendaService vendaService;

    private Produto arroz;
    private Produto camiseta;
    private Caixa caixa;
    private Venda venda;

    // roda antes de CADA teste: todo teste começa com produtos, caixa e venda "novinhos"
    @BeforeEach
    void prepararCenario() {
        arroz = new Alimento(3, "Arroz 5kg", new BigDecimal("30.00"), 50, "31/12/2026");
        camiseta = new Roupa(2, "Camiseta", new BigDecimal("80.00"), 20, "M");
        caixa = new Caixa(1, "Ana", new BigDecimal("100.00"));

        venda = new Venda(caixa);
        venda.adicionarItem(arroz, 2);
        venda.adicionarItem(camiseta, 1);

        // total 140,00; o cliente paga com uma nota de 100 e uma de 50 -> troco de 10,00
        venda.adicionarPagamento(FormaPagamento.DINHEIRO, new BigDecimal("150.00"));
    }

    @Test
    @DisplayName("finalizar: baixa o estoque de cada item e marca a venda como FINALIZADA")
    void finalizarBaixaEstoque() {
        // ARRANGE (preparar): quando pedirem a venda 1, a despensa de mentira entrega a nossa venda
        when(vendaRepository.findById(1L)).thenReturn(Optional.of(venda));

        // ACT (agir)
        VendaResponse resposta = vendaService.finalizar(1L);

        // ASSERT (conferir)
        assertEquals(StatusVenda.FINALIZADA, resposta.status());
        assertNotNull(resposta.dataHoraFinalizacao());
        assertEquals(48, arroz.getEstoque());      // 50 - 2
        assertEquals(19, camiseta.getEstoque());   // 20 - 1
        assertEquals(new BigDecimal("140.00"), resposta.total());   // 2 x 30 + 1 x 80
        assertEquals(new BigDecimal("10.00"), resposta.troco());    // 150 - 140

        // verify = confere se o service CHAMOU a despensa para gravar a venda
        verify(vendaRepository).save(venda);
        // ...e se pediu para anotar a saída no histórico do estoque
        verify(estoqueService).registrarVenda(venda);
    }

    @Test
    @DisplayName("finalizar: se UM item não tem estoque, NENHUM estoque é baixado")
    void finalizarSemEstoqueNaoMexeEmNada() {
        when(vendaRepository.findById(1L)).thenReturn(Optional.of(venda));

        // alguém vendeu camisetas em outro caixa enquanto esta venda estava aberta
        camiseta.baixarEstoque(20);   // as 20 camisetas acabaram

        // assertThrows: o teste PASSA se essa exceção for lançada
        EstoqueInsuficienteException erro = assertThrows(EstoqueInsuficienteException.class,
                () -> vendaService.finalizar(1L));

        assertEquals("Estoque insuficiente de Camiseta. Disponível: 0", erro.getMessage());
        assertEquals(50, arroz.getEstoque());              // o arroz NÃO foi baixado
        assertEquals(StatusVenda.ABERTA, venda.getStatus()); // a venda continua aberta
        verify(vendaRepository, never()).save(any());       // e nada foi gravado
    }

    @Test
    @DisplayName("finalizar: venda sem itens é recusada")
    void finalizarVendaVazia() {
        Venda vazia = new Venda(caixa);
        when(vendaRepository.findById(2L)).thenReturn(Optional.of(vazia));

        assertThrows(IllegalArgumentException.class, () -> vendaService.finalizar(2L));
        assertEquals(StatusVenda.ABERTA, vazia.getStatus());
    }

    @Test
    @DisplayName("finalizar: não dá para finalizar duas vezes (o estoque não pode baixar em dobro)")
    void finalizarDuasVezes() {
        when(vendaRepository.findById(1L)).thenReturn(Optional.of(venda));

        vendaService.finalizar(1L);
        assertThrows(IllegalArgumentException.class, () -> vendaService.finalizar(1L));

        assertEquals(48, arroz.getEstoque());   // baixou só UMA vez
    }

    @Test
    @DisplayName("finalizar: venda que não existe dá RecursoNaoEncontradoException (vira 404)")
    void finalizarVendaInexistente() {
        // a despensa de mentira responde "não achei"
        when(vendaRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class, () -> vendaService.finalizar(99L));
    }

    // ---------------------------------------------------------------- cancelar

    @Test
    @DisplayName("cancelar venda ABERTA: vira CANCELADA e o estoque não muda (nunca foi baixado)")
    void cancelarVendaAberta() {
        when(vendaRepository.findById(1L)).thenReturn(Optional.of(venda));

        VendaResponse resposta = vendaService.cancelar(1L, true);

        assertEquals(StatusVenda.CANCELADA, resposta.status());
        assertNotNull(resposta.dataHoraCancelamento());
        assertEquals(50, arroz.getEstoque());
        assertEquals(20, camiseta.getEstoque());
        verify(vendaRepository).save(venda);
        // venda aberta nunca baixou estoque: não há estorno para anotar
        verify(estoqueService, never()).registrarEstorno(any());
    }

    @Test
    @DisplayName("cancelar venda FINALIZADA: devolve o estoque de cada item")
    void cancelarVendaFinalizadaDevolveEstoque() {
        when(vendaRepository.findById(1L)).thenReturn(Optional.of(venda));
        when(caixaService.dinheiroEmGaveta(caixa)).thenReturn(new BigDecimal("1000.00"));   // gaveta cheia
        vendaService.finalizar(1L);   // arroz 48, camiseta 19

        vendaService.cancelar(1L, true);

        assertEquals(StatusVenda.CANCELADA, venda.getStatus());
        assertEquals(50, arroz.getEstoque());      // voltou
        assertEquals(20, camiseta.getEstoque());   // voltou
        verify(estoqueService).registrarEstorno(venda);
    }

    @Test
    @DisplayName("operador NÃO pode estornar venda finalizada: 403 e nada muda")
    void operadorNaoEstorna() {
        when(vendaRepository.findById(1L)).thenReturn(Optional.of(venda));
        vendaService.finalizar(1L);   // arroz 48, camiseta 19

        // podeEstornar = false: quem pediu é operador
        assertThrows(SemPermissaoException.class, () -> vendaService.cancelar(1L, false));

        assertEquals(StatusVenda.FINALIZADA, venda.getStatus());   // continua finalizada
        assertEquals(48, arroz.getEstoque());                      // estoque não voltou
        verify(estoqueService, never()).registrarEstorno(any());
    }

    @Test
    @DisplayName("operador PODE cancelar venda ABERTA (o cliente desistiu)")
    void operadorCancelaVendaAberta() {
        when(vendaRepository.findById(1L)).thenReturn(Optional.of(venda));

        VendaResponse resposta = vendaService.cancelar(1L, false);

        assertEquals(StatusVenda.CANCELADA, resposta.status());
    }

    @Test
    @DisplayName("cancelar duas vezes é recusado (o estoque não pode voltar em dobro)")
    void cancelarDuasVezes() {
        when(vendaRepository.findById(1L)).thenReturn(Optional.of(venda));
        when(caixaService.dinheiroEmGaveta(caixa)).thenReturn(new BigDecimal("1000.00"));
        vendaService.finalizar(1L);
        vendaService.cancelar(1L, true);

        assertThrows(IllegalArgumentException.class, () -> vendaService.cancelar(1L, true));

        assertEquals(50, arroz.getEstoque());   // e não virou 52
    }

    @Test
    @DisplayName("venda CANCELADA não pode ser finalizada nem receber itens")
    void vendaCanceladaFicaTravada() {
        when(vendaRepository.findById(1L)).thenReturn(Optional.of(venda));
        vendaService.cancelar(1L, true);

        assertThrows(IllegalArgumentException.class, () -> vendaService.finalizar(1L));
        assertThrows(IllegalArgumentException.class, () -> venda.adicionarItem(arroz, 1));
        assertEquals(50, arroz.getEstoque());
    }

    @Test
    @DisplayName("cancelar venda que não existe dá RecursoNaoEncontradoException (vira 404)")
    void cancelarVendaInexistente() {
        when(vendaRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class, () -> vendaService.cancelar(99L, true));
    }

    @Test
    @DisplayName("cancelar venda em dinheiro sem dinheiro suficiente na gaveta é recusado")
    void cancelarSemDinheiroNaGaveta() {
        when(vendaRepository.findById(1L)).thenReturn(Optional.of(venda));
        vendaService.finalizar(1L);   // pagou 150 em dinheiro, levou 10 de troco: estorno seria de 140
        // depois de uma sangria, sobraram só R$ 100 na gaveta
        when(caixaService.dinheiroEmGaveta(caixa)).thenReturn(new BigDecimal("100.00"));

        IllegalArgumentException erro = assertThrows(IllegalArgumentException.class, () -> vendaService.cancelar(1L, true));

        assertEquals("Estorno de R$ 140.00 em dinheiro, mas a gaveta só tem R$ 100.00. "
                + "Faça um suprimento antes de cancelar.", erro.getMessage());
        assertEquals(StatusVenda.FINALIZADA, venda.getStatus());
        assertEquals(48, arroz.getEstoque());   // estoque não voltou
    }

    @Test
    @DisplayName("cancelar venda FINALIZADA de um caixa já FECHADO é recusado (estoque não volta)")
    void cancelarVendaDeCaixaFechado() {
        when(vendaRepository.findById(1L)).thenReturn(Optional.of(venda));
        vendaService.finalizar(1L);   // arroz 48
        caixa.fechar(BigDecimal.ZERO, BigDecimal.ZERO);               // o turno acabou e o caixa foi conferido

        assertThrows(IllegalArgumentException.class, () -> vendaService.cancelar(1L, true));

        assertEquals(StatusVenda.FINALIZADA, venda.getStatus());
        assertEquals(48, arroz.getEstoque());   // não devolveu
    }

    // ---------------------------------------------------------------- abrir

    @Test
    @DisplayName("abrir venda num caixa ABERTO funciona")
    void abrirVendaEmCaixaAberto() {
        when(caixaRepository.findById(1L)).thenReturn(Optional.of(caixa));
        // thenAnswer: "devolva o mesmo objeto que recebeu" (como o save de verdade faz)
        when(vendaRepository.save(any(Venda.class))).thenAnswer(chamada -> chamada.getArgument(0));

        VendaResponse resposta = vendaService.abrir(new AbrirVendaRequest(1L));

        assertEquals(StatusVenda.ABERTA, resposta.status());
    }

    @Test
    @DisplayName("abrir venda num caixa FECHADO é recusado e nada é gravado")
    void abrirVendaEmCaixaFechado() {
        caixa.fechar(BigDecimal.ZERO, BigDecimal.ZERO);
        when(caixaRepository.findById(1L)).thenReturn(Optional.of(caixa));

        assertThrows(IllegalArgumentException.class, () -> vendaService.abrir(new AbrirVendaRequest(1L)));
        verify(vendaRepository, never()).save(any());
    }

    @Test
    @DisplayName("abrir venda num caixa que não existe dá 404")
    void abrirVendaEmCaixaInexistente() {
        when(caixaRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class, () -> vendaService.abrir(new AbrirVendaRequest(99L)));
    }

    // uma venda com os mesmos itens, mas ainda sem pagamento (desconto só antes de pagar)
    private Venda vendaSemPagamento() {
        Venda nova = new Venda(caixa);
        nova.adicionarItem(arroz, 2);
        nova.adicionarItem(camiseta, 1);   // subtotal 140,00
        return nova;
    }

    @Test
    @DisplayName("desconto em %: o service usa o percentual e grava a venda")
    void aplicarDescontoPercentual() {
        when(vendaRepository.findById(1L)).thenReturn(Optional.of(vendaSemPagamento()));

        VendaResponse resposta = vendaService.aplicarDesconto(1L, new DescontoRequest(null, new BigDecimal("10")));

        assertEquals(new BigDecimal("140.00"), resposta.subtotal());
        assertEquals(new BigDecimal("14.00"), resposta.desconto());
        assertEquals(new BigDecimal("126.00"), resposta.total());
        verify(vendaRepository).save(any());
    }

    @Test
    @DisplayName("desconto em R$: o service usa o valor")
    void aplicarDescontoEmReais() {
        when(vendaRepository.findById(1L)).thenReturn(Optional.of(vendaSemPagamento()));

        VendaResponse resposta = vendaService.aplicarDesconto(1L, new DescontoRequest(new BigDecimal("15.50"), null));

        assertEquals(new BigDecimal("124.50"), resposta.total());
    }

    @Test
    @DisplayName("desconto recusado pela Venda não grava nada")
    void descontoRecusadoNaoGrava() {
        // a venda do @BeforeEach já tem pagamento: desconto é recusado
        when(vendaRepository.findById(1L)).thenReturn(Optional.of(venda));

        assertThrows(IllegalArgumentException.class,
                () -> vendaService.aplicarDesconto(1L, new DescontoRequest(new BigDecimal("10"), null)));
        verify(vendaRepository, never()).save(any());
    }

    @Test
    @DisplayName("pesquisar: o dia vira de 00:00 até 00:00 do dia seguinte")
    void pesquisarConverteDatas() {
        LocalDate dia = LocalDate.of(2026, 11, 30);
        Pageable pagina = PageRequest.of(0, 20);
        when(vendaRepository.pesquisar(1L, StatusVenda.FINALIZADA, dia.atStartOfDay(),
                dia.plusDays(1).atStartOfDay(), pagina))
                .thenReturn(new PageImpl<>(List.of(venda), pagina, 1));

        PaginaResponse<VendaResumoResponse> resposta =
                vendaService.pesquisar(1L, StatusVenda.FINALIZADA, dia, dia, pagina);

        assertEquals(1, resposta.totalElementos());
        assertEquals(3, resposta.conteudo().get(0).quantidadeItens());   // 2 arroz + 1 camiseta
        assertEquals(new BigDecimal("140.00"), resposta.conteudo().get(0).total());
    }

    @Test
    @DisplayName("pesquisar: data final antes da inicial é recusada sem ir ao banco")
    void pesquisarPeriodoInvertido() {
        assertThrows(IllegalArgumentException.class, () -> vendaService.pesquisar(null, null,
                LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 1), PageRequest.of(0, 20)));
        verify(vendaRepository, never()).pesquisar(any(), any(), any(), any(), any());
    }
}
