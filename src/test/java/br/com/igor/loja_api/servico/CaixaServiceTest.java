package br.com.igor.loja_api.servico;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import br.com.igor.loja_api.dto.AbrirCaixaRequest;
import br.com.igor.loja_api.dto.CaixaResponse;
import br.com.igor.loja_api.excecao.RecursoNaoEncontradoException;
import br.com.igor.loja_api.modelo.Caixa;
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
}
