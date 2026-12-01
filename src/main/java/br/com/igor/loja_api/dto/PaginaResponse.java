package br.com.igor.loja_api.dto;

import java.util.List;
import java.util.function.Function;

import org.springframework.data.domain.Page;

// uma "página" de resultados, igual para qualquer lista da API.
// <T> = "genérico": serve para página de Produto, de Venda, de Movimentação...
// exemplo: GET /produtos?page=0&size=20  ->  { "conteudo": [...20 produtos], "pagina": 0, ... }
public record PaginaResponse<T>(
        List<T> conteudo,
        int pagina,            // começa em 0 (a primeira página é a 0)
        int tamanho,           // quantos itens por página foram pedidos
        long totalElementos,   // quantos existem no total (em todas as páginas)
        int totalPaginas,
        boolean ultima         // true = não tem próxima página
) {

    // converte a Page do Spring (que traz entidades) numa PaginaResponse (que traz o que a API mostra).
    // conversor = como transformar cada item: ex.: VendaResumoResponse::de
    public static <E, T> PaginaResponse<T> de(Page<E> pagina, Function<E, T> conversor) {
        return new PaginaResponse<>(
                pagina.getContent().stream().map(conversor).toList(),
                pagina.getNumber(),
                pagina.getSize(),
                pagina.getTotalElements(),
                pagina.getTotalPages(),
                pagina.isLast());
    }

    // quando a entidade já é o que a API mostra (ex.: Produto), não precisa converter
    public static <T> PaginaResponse<T> de(Page<T> pagina) {
        return de(pagina, item -> item);
    }
}
