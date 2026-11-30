package br.com.igor.loja_api.modelo;

// como o cliente pagou
public enum FormaPagamento {
    DINHEIRO,        // o único que pode passar do total (e gerar troco)
    CARTAO_DEBITO,
    CARTAO_CREDITO,
    PIX;

    // cartão e PIX cobram o valor exato: não existe "troco de PIX"
    public boolean aceitaTroco() {
        return this == DINHEIRO;
    }
}
