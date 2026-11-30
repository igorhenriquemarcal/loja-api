package br.com.igor.loja_api.repositorio;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import br.com.igor.loja_api.modelo.Caixa;
import br.com.igor.loja_api.modelo.StatusCaixa;

public interface CaixaRepository extends JpaRepository<Caixa, Long> {

    // o Caixa 1 já tem um turno ABERTO? (não pode abrir dois turnos no mesmo caixa físico)
    boolean existsByNumeroAndStatus(int numero, StatusCaixa status);

    // todos os turnos com esse status, em ordem de número do caixa (ex.: os ABERTOS agora)
    List<Caixa> findByStatusOrderByNumero(StatusCaixa status);
}
