package br.com.igor.loja_api.servico;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.igor.loja_api.dto.AbrirCaixaRequest;
import br.com.igor.loja_api.dto.CaixaResponse;
import br.com.igor.loja_api.excecao.RecursoNaoEncontradoException;
import br.com.igor.loja_api.modelo.Caixa;
import br.com.igor.loja_api.modelo.StatusCaixa;
import br.com.igor.loja_api.modelo.StatusVenda;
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
        return CaixaResponse.de(caixaRepository.save(caixa));
    }

    @Transactional(readOnly = true)
    public CaixaResponse buscar(Long id) {
        return CaixaResponse.de(buscarCaixa(id));
    }

    // encerra o turno: não pode sobrar venda pela metade
    @Transactional
    public CaixaResponse fechar(Long id) {
        Caixa caixa = buscarCaixa(id);

        if (vendaRepository.existsByCaixaIdAndStatus(id, StatusVenda.ABERTA)) {
            throw new IllegalArgumentException("O caixa tem venda ABERTA. Finalize ou cancele antes de fechar.");
        }

        caixa.fechar();
        return CaixaResponse.de(caixaRepository.save(caixa));
    }

    private Caixa buscarCaixa(Long id) {
        return caixaRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Caixa " + id + " não encontrado."));
    }
}
