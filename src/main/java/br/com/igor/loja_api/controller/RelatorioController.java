package br.com.igor.loja_api.controller;

import io.swagger.v3.oas.annotations.tags.Tag;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.igor.loja_api.dto.ProdutoMaisVendidoResponse;
import br.com.igor.loja_api.dto.RelatorioVendasResponse;
import br.com.igor.loja_api.servico.RelatorioService;

// o garçom dos relatórios. Os filtros vêm na URL, depois do "?" (query string).
// @DateTimeFormat(iso = DATE): a data chega como texto "2026-12-01" e vira LocalDate
@Tag(name = "Relatórios", description = "Vendas por dia e produtos mais vendidos (somas feitas pelo banco). Só gerente.")
@RestController
@RequestMapping("/relatorios")
public class RelatorioController {

    private final RelatorioService relatorioService;

    public RelatorioController(RelatorioService relatorioService) {
        this.relatorioService = relatorioService;
    }

    // GET /relatorios/vendas-por-dia?inicio=2026-12-01&fim=2026-12-31   (sem datas = hoje)
    @GetMapping("/vendas-por-dia")
    public RelatorioVendasResponse vendasPorDia(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim) {
        return relatorioService.vendasPorDia(inicio, fim);
    }

    // GET /relatorios/produtos-mais-vendidos?inicio=2026-12-01&fim=2026-12-31&limite=5
    @GetMapping("/produtos-mais-vendidos")
    public List<ProdutoMaisVendidoResponse> produtosMaisVendidos(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
            @RequestParam(defaultValue = "10") int limite) {
        return relatorioService.produtosMaisVendidos(inicio, fim, limite);
    }
}
