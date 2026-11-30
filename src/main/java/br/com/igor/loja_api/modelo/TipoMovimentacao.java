package br.com.igor.loja_api.modelo;

// dinheiro que entra ou sai da gaveta SEM ser venda
public enum TipoMovimentacao {
    SUPRIMENTO,   // entra: reforço de troco (ex.: o gerente traz mais moedas)
    SANGRIA       // sai: retirada para o cofre (menos dinheiro exposto na gaveta)
}
