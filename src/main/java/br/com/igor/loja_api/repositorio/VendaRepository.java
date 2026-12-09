package br.com.igor.loja_api.repositorio;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.com.igor.loja_api.dto.ProdutoMaisVendidoResponse;
import br.com.igor.loja_api.modelo.StatusVenda;
import br.com.igor.loja_api.modelo.Venda;

// a "gaveta das comandas": save, findById, findAll... já vêm prontos do JpaRepository
// Long = tipo do id da Venda
public interface VendaRepository extends JpaRepository<Venda, Long> {

    // existe alguma venda com esse status nesse caixa?
    // "CaixaId" = o Spring navega venda.caixa.id sozinho
    boolean existsByCaixaIdAndStatus(Long caixaId, StatusVenda status);

    // todas as vendas de um caixa com esse status (ex.: as FINALIZADAS, para somar o dinheiro)
    List<Venda> findByCaixaIdAndStatus(Long caixaId, StatusVenda status);

    // SELECT COUNT(*) ... : quantas vendas com esse status o caixa tem
    long countByCaixaIdAndStatus(Long caixaId, StatusVenda status);

    // consulta de vendas com filtros OPCIONAIS, uma página por vez.
    // "(:status IS NULL OR v.status = :status)": se o filtro não veio (null), a condição é sempre
    // verdadeira e não filtra nada; se veio, compara. Assim UMA consulta serve para todas as combinações.
    // com Page na volta, o Spring cria sozinho o "SELECT COUNT(...)" com o mesmo WHERE
    // CAST nas datas: quando o filtro vem vazio (null), o PostgreSQL não consegue adivinhar
    // o TIPO de um "nada" e recusa a consulta ("não foi possível determinar o tipo do parâmetro").
    // o CAST diz "este nada é uma data/hora". O H2 adivinhava sozinho, por isso o teste não pegou.
    @Query("""
            SELECT v FROM Venda v
            WHERE (:caixaId IS NULL OR v.caixa.id = :caixaId)
              AND (:status IS NULL OR v.status = :status)
              AND (CAST(:inicio AS LocalDateTime) IS NULL OR v.dataHora >= :inicio)
              AND (CAST(:fim AS LocalDateTime) IS NULL OR v.dataHora < :fim)
            """)
    Page<Venda> pesquisar(@Param("caixaId") Long caixaId,
                          @Param("status") StatusVenda status,
                          @Param("inicio") LocalDateTime inicio,
                          @Param("fim") LocalDateTime fim,
                          Pageable pageable);

    // ---------------------------------------------------------------------
    // RELATÓRIOS: quando o nome do método não dá conta, escrevemos a consulta com @Query
    // ---------------------------------------------------------------------

    // JPQL: parece SQL, mas usa os nomes das CLASSES e dos CAMPOS Java (ItemVenda, i.venda, precoUnitario),
    // e não das tabelas. O Hibernate traduz para o SQL do banco.
    // "SELECT new ...(...)" já monta o record de resposta, linha por linha.
    // :inicio e :fim são parâmetros, ligados pelos @Param (nunca junte texto do usuário no SQL!)
    // o Pageable no fim vira o "LIMIT": só as N primeiras linhas
    @Query("""
            SELECT new br.com.igor.loja_api.dto.ProdutoMaisVendidoResponse(
                       p.codigo, p.nome, SUM(i.quantidade), SUM(i.quantidade * i.precoUnitario))
            FROM ItemVenda i
                JOIN i.venda v
                JOIN i.produto p
            WHERE v.status = br.com.igor.loja_api.modelo.StatusVenda.FINALIZADA
              AND v.dataHoraFinalizacao >= :inicio
              AND v.dataHoraFinalizacao < :fim
            GROUP BY p.codigo, p.nome
            ORDER BY SUM(i.quantidade) DESC, p.nome
            """)
    List<ProdutoMaisVendidoResponse> produtosMaisVendidos(@Param("inicio") LocalDateTime inicio,
                                                          @Param("fim") LocalDateTime fim,
                                                          Pageable limite);

    // SQL NATIVO (nativeQuery = true): SQL de verdade, com os nomes das TABELAS e COLUNAS do banco.
    // por que duas etapas? Se juntássemos venda com item_venda direto, uma venda de 3 itens
    // apareceria 3 vezes e o desconto dela seria somado 3 vezes.
    // então primeiro (lá dentro, a "tabela t") calculamos UMA linha por venda, com o subtotal dela;
    // depois (lá fora) agrupamos essas linhas por dia.
    @Query(nativeQuery = true, value = """
            SELECT t.dia            AS dia,
                   COUNT(*)         AS quantidade,
                   SUM(t.subtotal)  AS subtotal,
                   SUM(t.desconto)  AS descontos
            FROM (
                SELECT CAST(v.data_hora_finalizacao AS DATE) AS dia,
                       COALESCE(v.desconto, 0)                AS desconto,
                       (SELECT SUM(i.quantidade * i.preco_unitario)
                          FROM item_venda i
                         WHERE i.venda_id = v.id)              AS subtotal
                FROM venda v
                WHERE v.status = 'FINALIZADA'
                  AND v.data_hora_finalizacao >= :inicio
                  AND v.data_hora_finalizacao < :fim
            ) t
            GROUP BY t.dia
            ORDER BY t.dia
            """)
    List<VendasPorDiaLinha> vendasPorDia(@Param("inicio") LocalDateTime inicio,
                                         @Param("fim") LocalDateTime fim);
}
