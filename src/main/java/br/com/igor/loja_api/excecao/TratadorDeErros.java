package br.com.igor.loja_api.excecao;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import br.com.igor.loja_api.modelo.EstoqueInsuficienteException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

// trata os erros de TODOS os controllers num lugar só
@RestControllerAdvice
public class TratadorDeErros {

    // JSON quebrado ou com valor que não dá para converter (ex.: "forma": "CHEQUE", que não existe no enum)
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> tratarJsonInvalido(HttpMessageNotReadableException ex) {
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("erro", "Corpo da requisição inválido: confira o JSON e os valores aceitos "
                + "(ex.: forma = DINHEIRO, CARTAO_DEBITO, CARTAO_CREDITO ou PIX).");
        return ResponseEntity.badRequest().body(corpo);   // 400
    }

    // ficha que quebrou alguma regra do @Valid (@NotBlank, @Positive...)
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> tratarCamposInvalidos(MethodArgumentNotValidException ex) {
        Map<String, String> campos = new LinkedHashMap<>();
        for (FieldError erro : ex.getBindingResult().getFieldErrors()) {
            campos.put(erro.getField(), erro.getDefaultMessage());
        }

        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("erro", "Dados inválidos.");
        corpo.put("campos", campos);
        return ResponseEntity.badRequest().body(corpo);   // 400
    }

    // procurou algo (venda, produto, item) que não existe
    @ExceptionHandler(RecursoNaoEncontradoException.class)
    public ResponseEntity<Map<String, Object>> tratarNaoEncontrado(RecursoNaoEncontradoException ex) {
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("erro", ex.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(corpo);   // 404
    }

    // logado, mas o cargo não permite (ex.: operador tentando estornar venda finalizada)
    @ExceptionHandler(SemPermissaoException.class)
    public ResponseEntity<Map<String, Object>> tratarSemPermissao(SemPermissaoException ex) {
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("erro", ex.getMessage());
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(corpo);   // 403
    }

    // não tem produto suficiente na prateleira
    // 409 Conflict: o pedido é válido, mas conflita com a situação atual (o estoque)
    @ExceptionHandler(EstoqueInsuficienteException.class)
    public ResponseEntity<Map<String, Object>> tratarEstoqueInsuficiente(EstoqueInsuficienteException ex) {
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("erro", ex.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(corpo);   // 409
    }

    // regra de negócio recusada pelo service (código repetido, tipo inválido...)
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> tratarRegraDeNegocio(IllegalArgumentException ex) {
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("erro", ex.getMessage());
        return ResponseEntity.badRequest().body(corpo);   // 400
    }

    // parâmetro da URL que não dá para converter (ex.: ?inicio=ontem, ?limite=dez, ?status=PAGA)
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, Object>> tratarParametroInvalido(MethodArgumentTypeMismatchException ex) {
        String mensagem = "Valor inválido para '" + ex.getName() + "': " + ex.getValue() + ".";

        // uma dica conforme o TIPO que o parâmetro esperava
        Class<?> tipo = ex.getRequiredType();
        if (tipo == LocalDate.class) {
            mensagem += " Use o formato AAAA-MM-DD (ex.: 2026-12-01).";
        } else if (tipo != null && tipo.isEnum()) {
            // getEnumConstants() = todos os valores do enum (ex.: ABERTA, FINALIZADA, CANCELADA)
            mensagem += " Valores aceitos: " + Arrays.toString(tipo.getEnumConstants()) + ".";
        }

        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("erro", mensagem);
        return ResponseEntity.badRequest().body(corpo);   // 400
    }

    // ordenação por um campo que não existe (ex.: GET /produtos?sort=xyz)
    @ExceptionHandler(PropertyReferenceException.class)
    public ResponseEntity<Map<String, Object>> tratarOrdenacaoInvalida(PropertyReferenceException ex) {
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("erro", "Não dá para ordenar por '" + ex.getPropertyName() + "': esse campo não existe.");
        return ResponseEntity.badRequest().body(corpo);   // 400
    }

    // o banco recusou porque outro registro depende deste (chave estrangeira).
    // ex.: apagar um produto que está numa venda. Antes isso virava um 500 feio
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Object>> tratarRegistroEmUso(DataIntegrityViolationException ex) {
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("erro", "Não foi possível concluir: este registro está ligado a outros dados (ex.: vendas).");
        return ResponseEntity.status(HttpStatus.CONFLICT).body(corpo);   // 409
    }
}