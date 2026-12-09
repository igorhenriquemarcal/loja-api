package br.com.igor.loja_api.servico;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.igor.loja_api.dto.AbrirVendaRequest;
import br.com.igor.loja_api.dto.DescontoRequest;
import br.com.igor.loja_api.dto.PaginaResponse;
import br.com.igor.loja_api.dto.VendaResumoResponse;
import br.com.igor.loja_api.dto.ItemVendaRequest;
import br.com.igor.loja_api.dto.PagamentoRequest;
import br.com.igor.loja_api.dto.VendaResponse;
import br.com.igor.loja_api.excecao.RecursoNaoEncontradoException;
import br.com.igor.loja_api.excecao.SemPermissaoException;
import br.com.igor.loja_api.modelo.Caixa;
import br.com.igor.loja_api.modelo.Produto;
import br.com.igor.loja_api.modelo.StatusVenda;
import br.com.igor.loja_api.modelo.Venda;
import br.com.igor.loja_api.repositorio.CaixaRepository;
import br.com.igor.loja_api.repositorio.ProdutoRepository;
import br.com.igor.loja_api.repositorio.VendaRepository;

@Service
public class VendaService {

    private final VendaRepository vendaRepository;
    private final ProdutoRepository produtoRepository;
    private final CaixaRepository caixaRepository;
    private final CaixaService caixaService;
    private final EstoqueService estoqueService;

    // a cozinha da venda precisa de três despensas (comandas, produtos e caixas),
    // pede ajuda à cozinha do caixa (quanto dinheiro tem na gaveta)
    // e à cozinha do estoque (anotar no histórico o que saiu e o que voltou)
    public VendaService(VendaRepository vendaRepository, ProdutoRepository produtoRepository,
                        CaixaRepository caixaRepository, CaixaService caixaService,
                        EstoqueService estoqueService) {
        this.vendaRepository = vendaRepository;
        this.produtoRepository = produtoRepository;
        this.caixaRepository = caixaRepository;
        this.caixaService = caixaService;
        this.estoqueService = estoqueService;
    }

    // @Transactional: tudo dentro do método acontece numa "transação" do banco
    // a venda nasce dentro de um turno de caixa, que precisa estar ABERTO
    @Transactional
    public VendaResponse abrir(AbrirVendaRequest dados) {
        Caixa caixa = caixaRepository.findById(dados.caixaId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Caixa " + dados.caixaId() + " não encontrado."));

        Venda venda = vendaRepository.save(new Venda(caixa));   // o construtor recusa caixa fechado
        return VendaResponse.de(venda);
    }

    // a lista de vendas, com filtros opcionais (null = não filtra) e uma página por vez
    @Transactional(readOnly = true)
    public PaginaResponse<VendaResumoResponse> pesquisar(Long caixaId, StatusVenda status,
                                                         LocalDate inicio, LocalDate fim, Pageable pageable) {
        if (inicio != null && fim != null && fim.isBefore(inicio)) {
            throw new IllegalArgumentException("A data final (" + fim + ") é anterior à inicial (" + inicio + ").");
        }
        // mesmo truque dos relatórios: de 00:00 do início até ANTES de 00:00 do dia seguinte ao fim
        LocalDateTime comeco = inicio != null ? inicio.atStartOfDay() : null;
        LocalDateTime depoisDoFim = fim != null ? fim.plusDays(1).atStartOfDay() : null;

        return PaginaResponse.de(vendaRepository.pesquisar(caixaId, status, comeco, depoisDoFim, pageable),
                VendaResumoResponse::de);
    }

    @Transactional(readOnly = true)
    public VendaResponse buscar(Long id) {
        return VendaResponse.de(buscarVenda(id));
    }

    @Transactional
    public VendaResponse adicionarItem(Long vendaId, ItemVendaRequest dados) {
        Venda venda = buscarVenda(vendaId);
        Produto produto = buscarProduto(dados);

        venda.adicionarItem(produto, dados.quantidade());   // a regra mora na própria Venda

        vendaRepository.flush();   // grava agora, para o item novo já ganhar o id na resposta
        return VendaResponse.de(venda);
    }

    @Transactional
    public VendaResponse removerItem(Long vendaId, Long itemId) {
        Venda venda = buscarVenda(vendaId);
        venda.removerItem(itemId);
        vendaRepository.flush();
        return VendaResponse.de(venda);
    }

    @Transactional
    public VendaResponse adicionarPagamento(Long vendaId, PagamentoRequest dados) {
        Venda venda = buscarVenda(vendaId);
        venda.adicionarPagamento(dados.forma(), dados.valor());
        vendaRepository.flush();   // para o pagamento novo já ganhar o id na resposta
        return VendaResponse.de(venda);
    }

    @Transactional
    public VendaResponse removerPagamento(Long vendaId, Long pagamentoId) {
        Venda venda = buscarVenda(vendaId);
        venda.removerPagamento(pagamentoId);
        vendaRepository.flush();
        return VendaResponse.de(venda);
    }

    // desconto em R$ ou em %: o request garante que veio só um dos dois
    @Transactional
    public VendaResponse aplicarDesconto(Long vendaId, DescontoRequest dados) {
        Venda venda = buscarVenda(vendaId);
        if (dados.percentual() != null) {
            venda.aplicarDescontoPercentual(dados.percentual());
        } else {
            venda.aplicarDesconto(dados.valor());
        }
        vendaRepository.save(venda);
        return VendaResponse.de(venda);
    }

    @Transactional
    public VendaResponse removerDesconto(Long vendaId) {
        Venda venda = buscarVenda(vendaId);
        venda.removerDesconto();
        vendaRepository.save(venda);
        return VendaResponse.de(venda);
    }

    // fecha a venda e baixa o estoque de todos os itens.
    // @Transactional = "tudo ou nada": se QUALQUER coisa der erro no meio (RuntimeException),
    // o Spring desfaz tudo (rollback) e o banco fica como estava antes
    @Transactional
    public VendaResponse finalizar(Long vendaId) {
        Venda venda = buscarVenda(vendaId);
        venda.finalizar();              // muda status e estoque dos produtos (em memória)
        vendaRepository.save(venda);    // deixa explícito: grava a venda (os produtos vão junto no commit)
        estoqueService.registrarVenda(venda);   // uma linha no histórico para cada item (mesma transação)
        return VendaResponse.de(venda);
    }

    // cancela a venda; se ela já estava finalizada, devolve o estoque (tudo ou nada, de novo).
    // podeEstornar: quem pediu é gerente? Cancelar venda ABERTA (cliente desistiu) qualquer um pode;
    // estornar venda FINALIZADA (o dinheiro já entrou) só o gerente.
    // a regra fica AQUI e não na URL porque depende do status da venda, que só o service conhece
    @Transactional
    public VendaResponse cancelar(Long vendaId, boolean podeEstornar) {
        Venda venda = buscarVenda(vendaId);
        // guarda ANTES de cancelar: só venda que estava finalizada mexeu no estoque
        boolean estavaFinalizada = venda.getStatus() == StatusVenda.FINALIZADA;

        if (estavaFinalizada && !podeEstornar) {
            throw new SemPermissaoException("Só o gerente pode estornar uma venda finalizada.");
        }

        venda.cancelar(caixaService.dinheiroEmGaveta(venda.getCaixa()));
        vendaRepository.save(venda);
        if (estavaFinalizada) {
            estoqueService.registrarEstorno(venda);
        }
        return VendaResponse.de(venda);
    }

    private Venda buscarVenda(Long id) {
        return vendaRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Venda " + id + " não encontrada."));
    }

    // o produto chega pelo código de barras (bip) ou pelo código interno (digitado)
    private Produto buscarProduto(ItemVendaRequest dados) {
        if (dados.codigoBarras() != null) {
            return produtoRepository.findByCodigoBarras(dados.codigoBarras())
                    .orElseThrow(() -> new RecursoNaoEncontradoException(
                            "Nenhum produto com o código de barras " + dados.codigoBarras() + "."));
        }
        if (dados.codigoProduto() != null) {
            return produtoRepository.findById(dados.codigoProduto())
                    .orElseThrow(() -> new RecursoNaoEncontradoException(
                            "Produto " + dados.codigoProduto() + " não encontrado."));
        }
        throw new IllegalArgumentException("Informe o codigoBarras ou o codigoProduto.");
    }
}
