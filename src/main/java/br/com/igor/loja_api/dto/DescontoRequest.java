package br.com.igor.loja_api.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Positive;

// a "ficha" que chega no POST /vendas/{id}/desconto. Vem UM dos dois:
//   { "valor": 10.00 }       -> R$ 10,00 de desconto
//   { "percentual": 5 }      -> 5% do subtotal
public record DescontoRequest(

        @Positive(message = "O valor do desconto deve ser maior que zero.")
        @Digits(integer = 8, fraction = 2, message = "O valor deve ter no máximo 2 casas decimais.")
        BigDecimal valor,

        @Positive(message = "O percentual deve ser maior que zero.")
        @Digits(integer = 3, fraction = 2, message = "O percentual deve ter no máximo 2 casas decimais.")
        BigDecimal percentual
) {

    // regra que olha os DOIS campos juntos: o Bean Validation chama este método
    // e, se der false, devolve o erro com o nome "umDosDois" (o "is" some do nome)
    @AssertTrue(message = "Informe o valor OU o percentual do desconto (só um dos dois).")
    public boolean isUmDosDois() {
        return (valor == null) != (percentual == null);   // != entre booleanos = "ou exclusivo"
    }
}
