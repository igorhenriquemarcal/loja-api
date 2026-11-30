package br.com.igor.loja_api.servico;

import java.math.BigDecimal;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.igor.loja_api.dto.AbrirCaixaRequest;
import br.com.igor.loja_api.dto.CaixaResponse;
import br.com.igor.loja_api.dto.MovimentacaoRequest;
import br.com.igor.loja_api.excecao.RecursoNaoEncontradoException;
import br.com.igor.loja_api.modelo.Caixa;
import br.com.igor.loja_api.modelo.FormaPagamento;
import br.com.igor.loja_api.modelo.StatusCaixa;
import br.com.igor.loja_api.modelo.StatusVenda;
import br.com.igor.loja_api.modelo.Venda;
import br.com.igor.loja_api.repositorio.CaixaRepository;
import br.com.igor.loja_api.repositorio.VendaRepository;

@Service
public class CaixaService {

    private final CaixaRepository caixaRepository;
    private final VendaRepository vendaRepository;

    public CaixaService(CaixaRepository caixaRepository, VendaRepository vendaRepository) {
        this.caixaRepository = caixaRepository;
        this.vendaRepository = vendaRepository;
    }

    // começa um turno: um caixa físico só pode ter UM turno aberto por vez
    @Transactional
    public CaixaResponse abrir(AbrirCaixaRequest dados) {
        if (caixaRepository.existsByNumeroAndStatus(dados.numero(), StatusCaixa.ABERTO)) {
            throw new IllegalArgumentException("O caixa " + dados.numero() + " já está aberto. Feche antes de abrir de novo.");
        }

        Caixa caixa = new Caixa(dados.numero(), dados.operador().trim(), dados.valorAbertura());
        caixa = caixaRepository.save(caixa);
        return CaixaResponse.de(caixa, BigDecimal.ZERO);   // turno novinho: nenhuma venda ainda
    }

    @Transactional(readOnly = true)
    public CaixaResponse buscar(Long id) {
        return CaixaResponse.de(buscarCaixa(id), dinheiroDasVendas(id));
    }

    // põe dinheiro na gaveta
    @Transactional
    public CaixaResponse registrarSuprimento(Long id, MovimentacaoRequest dados) {
        Caixa caixa = buscarCaixa(id);
        caixa.registrarSuprimento(dados.valor(), dados.motivo().trim());
        caixaRepository.flush();   // grava agora, para a movimentação já ter id na resposta
        return CaixaResponse.de(caixa, dinheiroDasVendas(id));
    }

    // tira dinheiro da gaveta, sem deixar passar do que existe lá
    @Transactional
    public CaixaResponse registrarSangria(Long id, MovimentacaoRequest dados) {
        Caixa caixa = buscarCaixa(id);

        // calcula UMA vez e usa o mesmo valor na regra e na resposta
        BigDecimal dinheiroDasVendas = dinheiroDasVendas(id);
        caixa.registrarSangria(dados.valor(), dados.motivo().trim(), dinheiroDasVendas);

        caixaRepository.flush();
        return CaixaResponse.de(caixa, dinheiroDasVendas);
    }

    // encerra o turno: não pode sobrar venda pela metade
    @Transactional
    public CaixaResponse fechar(Long id) {
        Caixa caixa = buscarCaixa(id);

        if (vendaRepository.existsByCaixaIdAndStatus(id, StatusVenda.ABERTA)) {
            throw new IllegalArgumentException("O caixa tem venda ABERTA. Finalize ou cancele antes de fechar.");
        }

        caixa.fechar();
        return CaixaResponse.de(caixaRepository.save(caixa), dinheiroDasVendas(id));
    }

    // quanto há em espécie na gaveta agora (usado pelo VendaService no estorno)
    public BigDecimal dinheiroEmGaveta(Caixa caixa) {
        return caixa.dinheiroEmGaveta(dinheiroDasVendas(caixa.getId()));
    }

    // dinheiro (em espécie) que as vendas FINALIZADAS deixaram na gaveta:
    // o que o cliente deu em dinheiro menos o troco que voltou para ele.
    // vendas canceladas não entram (o dinheiro foi devolvido)
    private BigDecimal dinheiroDasVendas(Long caixaId) {
        BigDecimal soma = BigDecimal.ZERO;
        for (Venda venda : vendaRepository.findByCaixaIdAndStatus(caixaId, StatusVenda.FINALIZADA)) {
            soma = soma.add(venda.getTotalPagoEm(FormaPagamento.DINHEIRO)).subtract(venda.getTroco());
        }
        return soma;
    }

    private Caixa buscarCaixa(Long id) {
        return caixaRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Caixa " + id + " não encontrado."));
    }
}
