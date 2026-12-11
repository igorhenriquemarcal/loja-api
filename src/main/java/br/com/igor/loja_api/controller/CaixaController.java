package br.com.igor.loja_api.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.List;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.igor.loja_api.dto.AbrirCaixaRequest;
import br.com.igor.loja_api.dto.CaixaResponse;
import br.com.igor.loja_api.dto.FecharCaixaRequest;
import br.com.igor.loja_api.dto.MovimentacaoRequest;
import br.com.igor.loja_api.dto.ResumoCaixaResponse;
import br.com.igor.loja_api.seguranca.UsuarioAtual;
import br.com.igor.loja_api.servico.CaixaService;

@Tag(name = "Caixas", description = "Turnos de caixa: abrir, sangria, suprimento, fechar com conferência cega e resumo.")
@RestController
@RequestMapping("/caixas")
public class CaixaController {

    private final CaixaService caixaService;
    private final UsuarioAtual usuarioAtual;

    public CaixaController(CaixaService caixaService, UsuarioAtual usuarioAtual) {
        this.caixaService = caixaService;
        this.usuarioAtual = usuarioAtual;
    }

    // POST /caixas  -> abre um turno  { "numero": 1, "valorAbertura": 100.00 }
    // o operador é quem está logado
    @PostMapping
    public ResponseEntity<CaixaResponse> abrir(@Valid @RequestBody AbrirCaixaRequest dados,
                                               Authentication autenticacao) {
        CaixaResponse caixa = caixaService.abrir(dados, usuarioAtual.nome(autenticacao));
        return ResponseEntity.status(HttpStatus.CREATED).body(caixa);   // 201
    }

    // GET /caixas/abertos  -> lista os turnos abertos agora
    // (o Spring prefere o caminho fixo "/abertos" ao "/{id}", então não há confusão)
    @GetMapping("/abertos")
    public List<CaixaResponse> listarAbertos() {
        return caixaService.listarAbertos();
    }

    // GET /caixas/1
    @GetMapping("/{id}")
    public CaixaResponse buscar(@PathVariable Long id) {
        return caixaService.buscar(id);
    }

    // POST /caixas/1/suprimentos  -> põe dinheiro na gaveta  { "valor": 50.00, "motivo": "Mais moedas" }
    @PostMapping("/{id}/suprimentos")
    public CaixaResponse registrarSuprimento(@PathVariable Long id, @Valid @RequestBody MovimentacaoRequest dados) {
        return caixaService.registrarSuprimento(id, dados);
    }

    // POST /caixas/1/sangrias  -> tira dinheiro da gaveta  { "valor": 500.00, "motivo": "Cofre" }
    @Operation(summary = "Tira dinheiro da gaveta (ex.: para o cofre); não pode passar do que há na gaveta")
    @PostMapping("/{id}/sangrias")
    public CaixaResponse registrarSangria(@PathVariable Long id, @Valid @RequestBody MovimentacaoRequest dados) {
        return caixaService.registrarSangria(id, dados);
    }

    // POST /caixas/1/fechar  -> encerra o turno com a conferência  { "valorContado": 185.00 }
    @Operation(summary = "Fecha o turno com conferência cega: informe o dinheiro contado; a diferença fica registrada")
    @PostMapping("/{id}/fechar")
    public CaixaResponse fechar(@PathVariable Long id, @Valid @RequestBody FecharCaixaRequest dados) {
        return caixaService.fechar(id, dados);
    }

    // GET /caixas/1/resumo  -> relatório do turno: vendas por forma de pagamento e conferência da gaveta
    @GetMapping("/{id}/resumo")
    public ResumoCaixaResponse resumo(@PathVariable Long id) {
        return caixaService.resumo(id);
    }
}
