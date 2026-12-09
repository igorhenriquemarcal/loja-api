package br.com.igor.loja_api.modelo;

// o "cargo" de quem usa o PDV (as permissões de cada um vêm no próximo passo)
public enum Perfil {
    OPERADOR,   // abre caixa, vende, recebe
    GERENTE     // tudo do operador + estornos, ajustes, relatórios, usuários
}
