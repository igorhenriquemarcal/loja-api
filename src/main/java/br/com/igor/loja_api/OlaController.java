package br.com.igor.loja_api;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.tags.Tag;

// o primeiro endpoint do projeto (o "olá, mundo" da API): fica como lembrança e teste de que ela está no ar
@Tag(name = "Início", description = "Os primeiros endpoints do projeto: servem para ver se a API está no ar.")
@RestController
public class OlaController {

    @GetMapping("/ola")
    public String ola() {
        return "Olá, API da loja!";
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        return Map.of(
                "loja", "Loja Java",
                "online", true,
                "produtosCadastrados", 0
        );
    }
}