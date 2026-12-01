package br.com.igor.loja_api.servico;

import java.math.BigDecimal;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.igor.loja_api.dto.PaginaResponse;
import br.com.igor.loja_api.dto.ProdutoRequest;
import br.com.igor.loja_api.dto.ProdutoUpdateRequest;
import br.com.igor.loja_api.modelo.Alimento;
import br.com.igor.loja_api.modelo.Eletronico;
import br.com.igor.loja_api.modelo.Produto;
import br.com.igor.loja_api.modelo.Roupa;
import br.com.igor.loja_api.repositorio.ProdutoRepository;

@Service
public class ProdutoService {

    private final ProdutoRepository repositorio;
    private final EstoqueService estoqueService;

    // o Spring entrega o repositório e a cozinha do estoque prontos aqui
    public ProdutoService(ProdutoRepository repositorio, EstoqueService estoqueService) {
        this.repositorio = repositorio;
        this.estoqueService = estoqueService;

        // dados de exemplo: só entram se o banco estiver vazio
        if (repositorio.count() == 0) {
            repositorio.save(new Eletronico(1, "Fone", new BigDecimal("200.00"), 5, 12));
            repositorio.save(new Roupa(2, "Camiseta", new BigDecimal("80.00"), 20, "M"));
            repositorio.save(new Alimento(3, "Arroz 5kg", new BigDecimal("30.00"), 50, "31/12/2026"));
        }
    }

    // uma página de produtos; com nome, filtra por "contém" (sem ligar para maiúsculas)
    public PaginaResponse<Produto> listar(String nome, Pageable pageable) {
        if (nome == null || nome.isBlank()) {
            return PaginaResponse.de(repositorio.findAll(pageable));   // findAll(Pageable) já vem pronto
        }
        return PaginaResponse.de(repositorio.findByNomeContainingIgnoreCase(nome.trim(), pageable));
    }

    // devolve null se não existir
    public Produto buscar(int codigo) {
        return repositorio.findById(codigo).orElse(null);
    }

    // o que o caixa usa ao "bipar" o produto; devolve null se não existir
    public Produto buscarPorCodigoBarras(String codigoBarras) {
        return repositorio.findByCodigoBarras(codigoBarras).orElse(null);
    }

    // cria o produto do tipo certo
    // (os campos já chegam conferidos pelo @Valid do controller; aqui ficam só as regras de negócio)
    // @Transactional: o produto e a movimentação de "Estoque inicial" são gravados juntos (ou nenhum)
    @Transactional
    public Produto cadastrar(ProdutoRequest dados) {
        // 1. o código já existe?
        if (repositorio.existsById(dados.codigo())) {
            throw new IllegalArgumentException("Já existe um produto com o código " + dados.codigo() + ".");
        }

        // 2. o código de barras (se veio) já está em outro produto?
        if (dados.codigoBarras() != null && repositorio.existsByCodigoBarras(dados.codigoBarras())) {
            throw new IllegalArgumentException("Já existe um produto com o código de barras " + dados.codigoBarras() + ".");
        }

        // 3. monta o produto conforme o tipo
        String nome = dados.nome().trim();
        String extra = dados.extra().trim();
        Produto produto;

        switch (dados.tipo().toUpperCase()) {
            case "ELETRONICO":
                int garantia;
                try {
                    garantia = Integer.parseInt(extra);
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("Para eletrônico, o extra deve ser a garantia em meses.");
                }
                produto = new Eletronico(dados.codigo(), nome, dados.preco(), dados.estoque(), garantia);
                break;
            case "ROUPA":
                produto = new Roupa(dados.codigo(), nome, dados.preco(), dados.estoque(), extra.toUpperCase());
                break;
            case "ALIMENTO":
                produto = new Alimento(dados.codigo(), nome, dados.preco(), dados.estoque(), extra);
                break;
            default:
                throw new IllegalArgumentException("Tipo inválido. Use ELETRONICO, ROUPA ou ALIMENTO.");
        }

        // 4. guarda no banco
        produto.setCodigoBarras(dados.codigoBarras());
        Produto salvo = repositorio.save(produto);
        estoqueService.registrarEstoqueInicial(salvo);   // o histórico já começa com a entrada inicial
        return salvo;
    }

    // devolve o produto alterado, ou null se o código não existir
    public Produto atualizar(int codigo, ProdutoUpdateRequest dados) {
        Produto produto = repositorio.findById(codigo).orElse(null);
        if (produto == null) {
            return null;
        }

        // o código de barras não pode estar em OUTRO produto (no próprio, tudo bem)
        if (dados.codigoBarras() != null
                && repositorio.existsByCodigoBarrasAndCodigoNot(dados.codigoBarras(), codigo)) {
            throw new IllegalArgumentException("Já existe um produto com o código de barras " + dados.codigoBarras() + ".");
        }

        produto.setNome(dados.nome().trim());
        produto.setPreco(dados.preco());
        // o estoque NÃO muda aqui: use /produtos/{codigo}/estoque/entradas ou /ajustes (que guardam histórico)
        produto.setCodigoBarras(dados.codigoBarras());
        return repositorio.save(produto);
    }

    // devolve true se removeu, false se o código não existia
    public boolean remover(int codigo) {
        if (!repositorio.existsById(codigo)) {
            return false;
        }
        // apagar o produto deixaria o histórico (e as vendas) apontando para o nada
        if (estoqueService.temHistorico(codigo)) {
            throw new IllegalArgumentException("O produto " + codigo
                    + " tem movimentações de estoque e não pode ser apagado.");
        }
        repositorio.deleteById(codigo);
        return true;
    }
}