package br.com.igor.loja_api.servico;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import br.com.igor.loja_api.dto.AbrirCaixaRequest;
import br.com.igor.loja_api.dto.CaixaResponse;
import br.com.igor.loja_api.dto.MovimentacaoRequest;
import br.com.igor.loja_api.excecao.RecursoNaoEncontradoException;
import br.com.igor.loja_api.modelo.Alimento;
import br.com.igor.loja_api.modelo.Caixa;
import br.com.igor.loja_api.modelo.FormaPagamento;
import br.com.igor.loja_api.modelo.Produto;
import br.com.igor.loja_api.modelo.Venda;
import br.com.igor.loja_api.modelo.StatusCaixa;
import br.com.igor.loja_api.modelo.StatusVenda;
import br.com.igor.loja_api.repositorio.CaixaRepository;
import br.com.igor.loja_api.repositorio.VendaRepository;

@ExtendWith(MockitoExtension.class)
class CaixaServiceTest {

    @Mock
    private CaixaRepository caixaRepository;

    @Mock
    private VendaRepository vendaRepository;

    @InjectMocks
    private CaixaService caixaService;

    private final AbrirCaixaRequest pedidoCaixa1 = new AbrirCaixaRequest(1, "Ana", new BigDecimal("100.00"));

    @Test
    @DisplayName("abrir: cria o turno ABERTO com o fundo de troco")
    void abrirCaixa() {
        when(caixaRepository.existsByNumeroAndStatus(1, StatusCaixa.ABERTO)).thenReturn(false);
        when(caixaRepository.save(any(Caixa.class))).thenAnswer(chamada -> chamada.getArgument(0));

        CaixaResponse resposta = caixaService.abrir(pedidoCaixa1);

        assertEquals(StatusCaixa.ABERTO, resposta.status());
        assertEquals("Ana", resposta.operador());
        assertEquals(new BigDecimal("100.00"), resposta.valorAbertura());
        assertNotNull(resposta.dataHoraAbertura());
    }

    @Test
    @DisplayName("abrir: o mesmo caixa físico não pode ter dois turnos abertos")
    void abrirCaixaJaAberto() {
        when(caixaRepository.existsByNumeroAndStatus(1, StatusCaixa.ABERTO)).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> caixaService.abrir(pedidoCaixa1));
        verify(caixaRepository, never()).save(any());
    }

    @Test
    @DisplayName("fechar: sem vendas abertas, o turno fecha")
    void fecharCaixa() {
        Caixa caixa = new Caixa(1, "Ana", new BigDecimal("100.00"));
        when(caixaRepository.findById(1L)).thenReturn(Optional.of(caixa));
        when(vendaRepository.existsByCaixaIdAndStatus(1L, StatusVenda.ABERTA)).thenReturn(false);
        when(caixaRepository.save(caixa)).thenReturn(caixa);

        CaixaResponse resposta = caixaService.fechar(1L);

        assertEquals(StatusCaixa.FECHADO, resposta.status());
        assertNotNull(resposta.dataHoraFechamento());
    }

    @Test
    @DisplayName("fechar: com venda ABERTA no caixa, é recusado")
    void fecharCaixaComVendaAberta() {
        Caixa caixa = new Caixa(1, "Ana", new BigDecimal("100.00"));
        when(caixaRepository.findById(1L)).thenReturn(Optional.of(caixa));
        when(vendaRepository.existsByCaixaIdAndStatus(1L, StatusVenda.ABERTA)).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> caixaService.fechar(1L));

        assertEquals(StatusCaixa.ABERTO, caixa.getStatus());
        verify(caixaRepository, never()).save(any());
    }

    @Test
    @DisplayName("fechar: caixa já fechado não fecha de novo")
    void fecharDuasVezes() {
        Caixa caixa = new Caixa(1, "Ana", new BigDecimal("100.00"));
        caixa.fechar();
        when(caixaRepository.findById(1L)).thenReturn(Optional.of(caixa));
        when(vendaRepository.existsByCaixaIdAndStatus(1L, StatusVenda.ABERTA)).thenReturn(false);

        assertThrows(IllegalArgumentException.class, () -> caixaService.fechar(1L));
    }

    @Test
    @DisplayName("fechar: caixa que não existe dá 404")
    void fecharCaixaInexistente() {
        when(caixaRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class, () -> caixaService.fechar(99L));
    }

    // ---------------------------------------------------------------- sangria e suprimento

    // monta uma venda FINALIZADA de R$ 60,00 (2 x arroz) paga do jeito que o teste pedir
    private Venda vendaFinalizada(Caixa caixa, FormaPagamento forma, String valorPago) {
        Produto arroz = new Alimento(3, "Arroz 5kg", new BigDecimal("30.00"), 50, "31/12/2026");
        Venda venda = new Venda(caixa);
        venda.adicionarItem(arroz, 2);
        venda.adicionarPagamento(forma, new BigDecimal(valorPago));
        venda.finalizar();
        return venda;
    }

    @Test
    @DisplayName("suprimento: aumenta o dinheiro na gaveta")
    void suprimentoAumentaGaveta() {
        Caixa caixa = new Caixa(1, "Ana", new BigDecimal("100.00"));
        when(caixaRepository.findById(1L)).thenReturn(Optional.of(caixa));

        CaixaResponse resposta = caixaService.registrarSuprimento(1L,
                new MovimentacaoRequest(new BigDecimal("50.00"), "Mais moedas"));

        assertEquals(new BigDecimal("50.00"), resposta.totalSuprimentos());
        assertEquals(new BigDecimal("150.00"), resposta.dinheiroEmGaveta());   // 100 + 50
        assertEquals(1, resposta.movimentacoes().size());
    }

    @Test
    @DisplayName("sangria: pode tirar até tudo o que está na gaveta (fundo + dinheiro das vendas - troco)")
    void sangriaAteOLimite() {
        Caixa caixa = new Caixa(1, "Ana", new BigDecimal("100.00"));
        // cliente pagou R$ 100 em dinheiro numa venda de R$ 60: entram 100, saem 40 de troco = +60 na gaveta
        Venda venda = vendaFinalizada(caixa, FormaPagamento.DINHEIRO, "100.00");
        when(caixaRepository.findById(1L)).thenReturn(Optional.of(caixa));
        when(vendaRepository.findByCaixaIdAndStatus(1L, StatusVenda.FINALIZADA)).thenReturn(List.of(venda));

        CaixaResponse resposta = caixaService.registrarSangria(1L,
                new MovimentacaoRequest(new BigDecimal("160.00"), "Cofre"));   // 100 + 60

        assertEquals(new BigDecimal("160.00"), resposta.totalSangrias());
        assertEquals(new BigDecimal("0.00"), resposta.dinheiroEmGaveta());
    }

    @Test
    @DisplayName("sangria: maior que o dinheiro na gaveta é recusada")
    void sangriaAcimaDoLimite() {
        Caixa caixa = new Caixa(1, "Ana", new BigDecimal("100.00"));
        when(caixaRepository.findById(1L)).thenReturn(Optional.of(caixa));
        // nenhum stub para findByCaixaIdAndStatus: o mock devolve lista vazia (nenhuma venda)

        IllegalArgumentException erro = assertThrows(IllegalArgumentException.class,
                () -> caixaService.registrarSangria(1L, new MovimentacaoRequest(new BigDecimal("100.01"), "Cofre")));

        assertEquals("Sangria de R$ 100.01 é maior que o dinheiro na gaveta (R$ 100.00).", erro.getMessage());
        assertEquals(0, caixa.getMovimentacoes().size());   // nada registrado
    }

    @Test
    @DisplayName("sangria: venda paga no PIX não coloca dinheiro na gaveta")
    void sangriaIgnoraPix() {
        Caixa caixa = new Caixa(1, "Ana", new BigDecimal("100.00"));
        Venda vendaPix = vendaFinalizada(caixa, FormaPagamento.PIX, "60.00");
        when(caixaRepository.findById(1L)).thenReturn(Optional.of(caixa));
        when(vendaRepository.findByCaixaIdAndStatus(1L, StatusVenda.FINALIZADA)).thenReturn(List.of(vendaPix));

        // a venda foi de R$ 60, mas no PIX: na gaveta continuam só os R$ 100 do fundo de troco
        assertThrows(IllegalArgumentException.class,
                () -> caixaService.registrarSangria(1L, new MovimentacaoRequest(new BigDecimal("150.00"), "Cofre")));
    }

    @Test
    @DisplayName("sangria e suprimento: caixa FECHADO não aceita")
    void movimentacaoEmCaixaFechado() {
        Caixa caixa = new Caixa(1, "Ana", new BigDecimal("100.00"));
        caixa.fechar();
        when(caixaRepository.findById(1L)).thenReturn(Optional.of(caixa));
        MovimentacaoRequest pedido = new MovimentacaoRequest(new BigDecimal("10.00"), "Teste");

        assertThrows(IllegalArgumentException.class, () -> caixaService.registrarSuprimento(1L, pedido));
        assertThrows(IllegalArgumentException.class, () -> caixaService.registrarSangria(1L, pedido));
    }
}
