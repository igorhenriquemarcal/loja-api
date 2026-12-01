package br.com.igor.loja_api.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

// JUnit puro: PageImpl é uma página "feita à mão", sem banco
class PaginaResponseTest {

    @Test
    @DisplayName("copia os números da página e converte cada item")
    void converte() {
        // página 1 (a segunda), 2 por página, 5 no total -> páginas: [a b] [c d] [e]
        PageImpl<String> pagina = new PageImpl<>(List.of("c", "d"), PageRequest.of(1, 2), 5);

        PaginaResponse<String> resposta = PaginaResponse.de(pagina, String::toUpperCase);

        assertEquals(List.of("C", "D"), resposta.conteudo());
        assertEquals(1, resposta.pagina());
        assertEquals(2, resposta.tamanho());
        assertEquals(5, resposta.totalElementos());
        assertEquals(3, resposta.totalPaginas());
        assertFalse(resposta.ultima());
    }

    @Test
    @DisplayName("última página")
    void ultimaPagina() {
        PageImpl<String> pagina = new PageImpl<>(List.of("e"), PageRequest.of(2, 2), 5);

        assertTrue(PaginaResponse.de(pagina).ultima());
    }
}
