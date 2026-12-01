package br.com.igor.loja_api.servico;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.igor.loja_api.dto.ProdutoMaisVendidoResponse;
import br.com.igor.loja_api.dto.RelatorioVendasResponse;
import br.com.igor.loja_api.dto.VendasPorDiaResponse;
import br.com.igor.loja_api.repositorio.VendaRepository;

// a cozinha dos relatórios: confere o período e pede as somas ao banco
@Service
public class RelatorioService {

    private static final int MAXIMO_DIAS = 366;   // um ano: evita relatórios gigantes por engano
    private static final int MAXIMO_LIMITE = 50;

    private final VendaRepository vendaRepository;

    public RelatorioService(VendaRepository vendaRepository) {
        this.vendaRepository = vendaRepository;
    }

    @Transactional(readOnly = true)
    public RelatorioVendasResponse vendasPorDia(LocalDate inicio, LocalDate fim) {
        Periodo periodo = Periodo.de(inicio, fim);

        List<VendasPorDiaResponse> dias = vendaRepository.vendasPorDia(periodo.comeco(), periodo.depoisDoFim())
                .stream()
                .map(VendasPorDiaResponse::de)
                .toList();

        // os totais do período: poucas linhas (no máximo 366), então somar aqui em Java é tranquilo
        long quantidade = 0;
        BigDecimal descontos = BigDecimal.ZERO;
        BigDecimal total = BigDecimal.ZERO;
        for (VendasPorDiaResponse dia : dias) {
            quantidade += dia.quantidadeVendas();
            descontos = descontos.add(dia.descontos());
            total = total.add(dia.total());
        }
        return new RelatorioVendasResponse(periodo.inicio(), periodo.fim(), dias, quantidade, descontos, total);
    }

    @Transactional(readOnly = true)
    public List<ProdutoMaisVendidoResponse> produtosMaisVendidos(LocalDate inicio, LocalDate fim, int limite) {
        if (limite < 1 || limite > MAXIMO_LIMITE) {
            throw new IllegalArgumentException("O limite deve ficar entre 1 e " + MAXIMO_LIMITE + ".");
        }
        Periodo periodo = Periodo.de(inicio, fim);
        // PageRequest.of(0, limite) = "a primeira página, com 'limite' linhas" -> vira LIMIT no SQL
        return vendaRepository.produtosMaisVendidos(periodo.comeco(), periodo.depoisDoFim(),
                PageRequest.of(0, limite));
    }

    // o período pedido, já conferido. "record" dentro da classe: um ajudante que só ela usa
    private record Periodo(LocalDate inicio, LocalDate fim) {

        // sem datas = hoje
        static Periodo de(LocalDate inicio, LocalDate fim) {
            LocalDate hoje = LocalDate.now();
            LocalDate i = inicio != null ? inicio : hoje;
            LocalDate f = fim != null ? fim : hoje;

            if (f.isBefore(i)) {
                throw new IllegalArgumentException("A data final (" + f + ") é anterior à inicial (" + i + ").");
            }
            if (ChronoUnit.DAYS.between(i, f) >= MAXIMO_DIAS) {
                throw new IllegalArgumentException("O período pode ter no máximo " + MAXIMO_DIAS + " dias.");
            }
            return new Periodo(i, f);
        }

        // 00:00 do primeiro dia
        LocalDateTime comeco() {
            return inicio.atStartOfDay();
        }

        // 00:00 do dia SEGUINTE ao último. A consulta usa "< depoisDoFim":
        // assim pega até 23:59:59.999... do último dia, sem perder venda nenhuma
        LocalDateTime depoisDoFim() {
            return fim.plusDays(1).atStartOfDay();
        }
    }
}
