package br.com.igor.loja_api.repositorio;

import java.math.BigDecimal;
import java.time.LocalDate;

// "projeção": o Spring Data cria um objeto com estes getters a partir das COLUNAS da consulta nativa.
// o nome de cada getter precisa bater com o apelido (AS) da coluna no SQL: getDia() <- "AS dia"
public interface VendasPorDiaLinha {

    LocalDate getDia();

    Long getQuantidade();

    BigDecimal getSubtotal();

    BigDecimal getDescontos();
}
