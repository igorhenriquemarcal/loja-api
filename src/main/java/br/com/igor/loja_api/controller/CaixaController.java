package br.com.igor.loja_api.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.igor.loja_api.dto.AbrirCaixaRequest;
import br.com.igor.loja_api.dto.CaixaResponse;
import br.com.igor.loja_api.servico.CaixaService;

@RestController
@RequestMapping("/caixas")
public class CaixaController {

    private final CaixaService caixaService;

    public CaixaController(CaixaService caixaService) {
        this.caixaService = caixaService;
    }

    // POST /caixas  -> abre um turno  { "numero": 1, "operador": "Ana", "valorAbertura": 100.00 }
    @PostMapping
    public ResponseEntity<CaixaResponse> abrir(@Valid @RequestBody AbrirCaixaRequest dados) {
        return ResponseEntity.status(HttpStatus.CREATED).body(caixaService.abrir(dados));   // 201
    }

    // GET /caixas/1
    @GetMapping("/{id}")
    public CaixaResponse buscar(@PathVariable Long id) {
        return caixaService.buscar(id);
    }

    // POST /caixas/1/fechar  -> encerra o turno
    @PostMapping("/{id}/fechar")
    public CaixaResponse fechar(@PathVariable Long id) {
        return caixaService.fechar(id);
    }
}
