package br.com.igor.loja_api.excecao;

// "você está logado, mas o seu cargo não permite isto" -> o TratadorDeErros devolve 403
// (diferente do 401, que é "não sei quem você é")
public class SemPermissaoException extends RuntimeException {

    public SemPermissaoException(String mensagem) {
        super(mensagem);
    }
}
