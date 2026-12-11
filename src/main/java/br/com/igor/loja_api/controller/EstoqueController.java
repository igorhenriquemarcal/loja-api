package br.com.igor.loja_api.controller;

import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.SortDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.igor.loja_api.dto.AjusteEstoqueRequest;
import br.com.igor.loja_api.dto.EntradaEstoqueRequest;
import br.com.igor.loja_api.dto.MovimentacaoEstoqueResponse;
import br.com.igor.loja_api.dto.PaginaResponse;
import br.com.igor.loja_api.servico.EstoqueService;

// o garçom do estoque. O {codigo} no meio da URL vira o parâmetro "codigo" de cada método
@Tag(name = "Estoque", description = "Entradas, ajustes (inventário) e o histórico de movimentações. Entrada e ajuste só gerente.")
@RestController
@RequestMapping("/produtos/{codigo}/estoque")
public class EstoqueController {

    private final EstoqueService estoqueService;

    public EstoqueController(EstoqueService estoqueService) {
        this.estoqueService = estoqueService;
    }

    // POST /produtos/3/estoque/entradas  { "quantidade": 10, "motivo": "NF 1234" }
    @PostMapping("/entradas")
    public ResponseEntity<MovimentacaoEstoqueResponse> darEntrada(@PathVariable int codigo,
                                                                  @Valid @RequestBody EntradaEstoqueRequest dados) {
        return ResponseEntity.status(HttpStatus.CREATED).body(estoqueService.darEntrada(codigo, dados));   // 201
    }

    // POST /produtos/3/estoque/ajustes  { "quantidadeContada": 45, "motivo": "Inventário" }
    @PostMapping("/ajustes")
    public ResponseEntity<MovimentacaoEstoqueResponse> ajustar(@PathVariable int codigo,
                                                               @Valid @RequestBody AjusteEstoqueRequest dados) {
        return ResponseEntity.status(HttpStatus.CREATED).body(estoqueService.ajustar(codigo, dados));   // 201
    }

    // GET /produtos/3/estoque/movimentacoes?page=0&size=20  -> o histórico, do mais novo para o mais antigo.
    // @SortDefault duas vezes: primeiro por data/hora, e no empate (mesmo instante) pelo id
    @GetMapping("/movimentacoes")
    public PaginaResponse<MovimentacaoEstoqueResponse> historico(
            @PathVariable int codigo,
            @PageableDefault(size = 20)
            @SortDefault.SortDefaults({
                    @SortDefault(sort = "dataHora", direction = Sort.Direction.DESC),
                    @SortDefault(sort = "id", direction = Sort.Direction.DESC)
            }) Pageable pageable) {
        return estoqueService.historico(codigo, pageable);
    }
}
