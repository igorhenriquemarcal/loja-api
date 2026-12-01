package br.com.igor.loja_api.servico;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import br.com.igor.loja_api.dto.RelatorioVendasResponse;
import br.com.igor.loja_api.repositorio.VendaRepository;
import br.com.igor.loja_api.repositorio.VendasPorDiaLinha;

// aqui o banco é de mentira: o SQL já foi testado no VendaRepositoryRelatorioTest.
// este teste confere só o que o SERVICE faz: validar o período e somar os totais
@ExtendWith(MockitoExtension.class)
class RelatorioServiceTest {

    @Mock
    private VendaRepository vendaRepository;

    @InjectMocks
    private RelatorioService relatorioService;

    // uma linha "de mentira" do relatório (o banco de verdade criaria isso sozinho)
    private record Linha(LocalDate dia, long quantidade, String subtotal, String descontos)
            implements VendasPorDiaLinha {
        public LocalDate getDia() { return dia; }
        public Long getQuantidade() { return quantidade; }
        public BigDecimal getSubtotal() { return new BigDecimal(subtotal); }
        public BigDecimal getDescontos() { return new BigDecimal(descontos); }
    }

    @Test
    @DisplayName("sem datas: usa hoje, de 00:00 até 00:00 de amanhã")
    void semDatasUsaHoje() {
        LocalDate hoje = LocalDate.now();

        RelatorioVendasResponse relatorio = relatorioService.vendasPorDia(null, null);

        assertEquals(hoje, relatorio.inicio());
        assertEquals(hoje, relatorio.fim());
        // eq(...) = "exatamente este valor" (quando um argumento usa eq/any, todos precisam usar)
        verify(vendaRepository).vendasPorDia(eq(hoje.atStartOfDay()), eq(hoje.plusDays(1).atStartOfDay()));
    }

    @Test
    @DisplayName("totais do período: soma as linhas dos dias")
    void totaisDoPeriodo() {
        LocalDate dia1 = LocalDate.of(2026, 12, 1);
        LocalDate dia2 = LocalDate.of(2026, 12, 2);
        when(vendaRepository.vendasPorDia(any(), any())).thenReturn(List.of(
                new Linha(dia1, 1, "200.00", "0.00"),
                new Linha(dia2, 2, "230.00", "14.00")));

        RelatorioVendasResponse relatorio = relatorioService.vendasPorDia(dia1, dia2);

        assertEquals(2, relatorio.dias().size());
        assertEquals(new BigDecimal("216.00"), relatorio.dias().get(1).total());   // 230 - 14
        assertEquals(3, relatorio.quantidadeVendas());
        assertEquals(new BigDecimal("14.00"), relatorio.descontos());
        assertEquals(new BigDecimal("416.00"), relatorio.total());                 // 200 + 216
    }

    @Test
    @DisplayName("data final antes da inicial é recusada, sem ir ao banco")
    void periodoInvertido() {
        assertThrows(IllegalArgumentException.class,
                () -> relatorioService.vendasPorDia(LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 1)));
        verify(vendaRepository, never()).vendasPorDia(any(), any());
    }

    @Test
    @DisplayName("período maior que um ano é recusado")
    void periodoGrandeDemais() {
        assertThrows(IllegalArgumentException.class,
                () -> relatorioService.vendasPorDia(LocalDate.of(2025, 1, 1), LocalDate.of(2026, 12, 1)));
    }

    @Test
    @DisplayName("mais vendidos: o limite vira a primeira página com N linhas")
    void limiteViraPagina() {
        LocalDate dia = LocalDate.of(2026, 12, 1);

        relatorioService.produtosMaisVendidos(dia, dia, 5);

        verify(vendaRepository).produtosMaisVendidos(dia.atStartOfDay(), dia.plusDays(1).atStartOfDay(),
                PageRequest.of(0, 5));
    }

    @Test
    @DisplayName("mais vendidos: limite fora de 1 a 50 é recusado")
    void limiteInvalido() {
        assertThrows(IllegalArgumentException.class, () -> relatorioService.produtosMaisVendidos(null, null, 0));
        assertThrows(IllegalArgumentException.class, () -> relatorioService.produtosMaisVendidos(null, null, 51));
    }
}
