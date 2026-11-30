package br.com.igor.loja_api.repositorio;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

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
}
