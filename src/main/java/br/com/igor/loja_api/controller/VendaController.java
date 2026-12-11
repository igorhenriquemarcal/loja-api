package br.com.igor.loja_api.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.time.LocalDate;

import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.igor.loja_api.dto.AbrirVendaRequest;
import br.com.igor.loja_api.dto.DescontoRequest;
import br.com.igor.loja_api.dto.PaginaResponse;
import br.com.igor.loja_api.dto.VendaResumoResponse;
import br.com.igor.loja_api.modelo.StatusVenda;
import br.com.igor.loja_api.seguranca.UsuarioAtual;
import br.com.igor.loja_api.dto.ItemVendaRequest;
import br.com.igor.loja_api.dto.PagamentoRequest;
import br.com.igor.loja_api.dto.VendaResponse;
import br.com.igor.loja_api.servico.VendaService;

// o garçom das vendas: recebe o pedido, passa para a cozinha (VendaService) e devolve a resposta.
// erros (404, 400) são devolvidos pelo TratadorDeErros, por isso não tem try/catch aqui
@Tag(name = "Vendas", description = "A venda no balcão: itens, desconto, pagamentos, finalizar e cancelar. Estornar venda finalizada só gerente.")
@RestController
@RequestMapping("/vendas")
public class VendaController {

    private final VendaService vendaService;

    public VendaController(VendaService vendaService) {
        this.vendaService = vendaService;
    }

    // POST /vendas  -> abre uma venda vazia num turno de caixa  { "caixaId": 1 }
    @PostMapping
    public ResponseEntity<VendaResponse> abrir(@Valid @RequestBody AbrirVendaRequest dados) {
        return ResponseEntity.status(HttpStatus.CREATED).body(vendaService.abrir(dados));   // 201
    }

    // GET /vendas                                    -> as 20 vendas mais recentes
    // GET /vendas?caixaId=1&status=FINALIZADA         -> filtra por caixa e status
    // GET /vendas?inicio=2026-11-30&fim=2026-11-30    -> só as de um dia
    // GET /vendas?page=1&size=10                      -> 2ª página, de 10 em 10
    @GetMapping
    public PaginaResponse<VendaResumoResponse> pesquisar(
            @RequestParam(required = false) Long caixaId,
            @RequestParam(required = false) StatusVenda status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
            @PageableDefault(size = 20, sort = "dataHora", direction = Sort.Direction.DESC) Pageable pageable) {
        return vendaService.pesquisar(caixaId, status, inicio, fim, pageable);
    }

    // GET /vendas/1  -> mostra a venda com itens e total
    @GetMapping("/{id}")
    public VendaResponse buscar(@PathVariable Long id) {
        return vendaService.buscar(id);   // 200
    }

    // POST /vendas/1/itens  -> passa um produto no caixa
    @PostMapping("/{id}/itens")
    public VendaResponse adicionarItem(@PathVariable Long id, @Valid @RequestBody ItemVendaRequest dados) {
        return vendaService.adicionarItem(id, dados);   // 200 + a venda atualizada
    }

    // POST /vendas/1/pagamentos  -> registra uma parte do pagamento  { "forma": "PIX", "valor": 100.00 }
    @PostMapping("/{id}/pagamentos")
    public VendaResponse adicionarPagamento(@PathVariable Long id, @Valid @RequestBody PagamentoRequest dados) {
        return vendaService.adicionarPagamento(id, dados);   // 200 + a venda com total pago, falta e troco
    }

    // DELETE /vendas/1/pagamentos/3  -> desfaz um pagamento (só com a venda aberta)
    @DeleteMapping("/{id}/pagamentos/{pagamentoId}")
    public VendaResponse removerPagamento(@PathVariable Long id, @PathVariable Long pagamentoId) {
        return vendaService.removerPagamento(id, pagamentoId);
    }

    // POST /vendas/1/desconto  -> { "valor": 10.00 } ou { "percentual": 5 }
    // (a venda tem UM desconto: mandar de novo troca o anterior)
    @Operation(summary = "Aplica desconto em R$ (valor) OU em % (percentual), só antes do primeiro pagamento")
    @PostMapping("/{id}/desconto")
    public VendaResponse aplicarDesconto(@PathVariable Long id, @Valid @RequestBody DescontoRequest dados) {
        return vendaService.aplicarDesconto(id, dados);
    }

    // DELETE /vendas/1/desconto  -> tira o desconto, o total volta ao subtotal
    @DeleteMapping("/{id}/desconto")
    public VendaResponse removerDesconto(@PathVariable Long id) {
        return vendaService.removerDesconto(id);
    }

    // POST /vendas/1/finalizar  -> cliente pagou: baixa o estoque e fecha a venda
    // (POST porque é uma AÇÃO que muda várias coisas, não só "trocar um campo")
    @Operation(summary = "Finaliza a venda: exige pagamento completo e baixa o estoque (tudo ou nada)")
    @PostMapping("/{id}/finalizar")
    public VendaResponse finalizar(@PathVariable Long id) {
        return vendaService.finalizar(id);   // 200 + a venda FINALIZADA
    }

    // POST /vendas/1/cancelar  -> desistência (aberta) ou estorno (finalizada, devolve o estoque)
    // não é DELETE: a venda continua existindo no histórico, só muda para CANCELADA
    // Authentication: o Spring entrega aqui quem está logado e os cargos dele
    @Operation(summary = "Cancela a venda. Aberta: qualquer um. Finalizada (estorno: devolve estoque e dinheiro): só gerente")
    @PostMapping("/{id}/cancelar")
    public VendaResponse cancelar(@PathVariable Long id, Authentication autenticacao) {
        return vendaService.cancelar(id, UsuarioAtual.ehGerente(autenticacao));   // 200 + a venda CANCELADA
    }

    // DELETE /vendas/1/itens/5  -> tira um item da venda
    @DeleteMapping("/{id}/itens/{itemId}")
    public VendaResponse removerItem(@PathVariable Long id, @PathVariable Long itemId) {
        return vendaService.removerItem(id, itemId);   // 200 + a venda atualizada
    }
}
