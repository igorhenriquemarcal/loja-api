package br.com.igor.loja_api.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

// a "capa" do cardápio da API (o Swagger). O conteúdo (endpoints, campos, respostas)
// o springdoc descobre sozinho lendo os controllers e os DTOs.
// páginas: http://localhost:8080/swagger-ui.html  (tela)  e  /v3/api-docs  (o JSON da especificação OpenAPI)
@Configuration
public class DocumentacaoConfig {

    private static final String LOGIN_BASIC = "loginBasic";

    @Bean
    public OpenAPI documentacao() {
        return new OpenAPI()
                .info(new Info()
                        .title("PDV Loja - API")
                        .version("1.0")
                        .description("""
                                API do ponto de venda: produtos, estoque, caixas, vendas, relatórios e usuários.

                                **Como testar aqui:** se você já entrou no PDV neste navegador, os pedidos usam
                                a sua sessão. Ou clique em **Authorize** e informe usuário e senha (HTTP Basic).

                                Algumas operações são só para **gerente** (respondem 403 para operador).
                                """))
                // diz ao Swagger que a API aceita usuário e senha no cabeçalho (o botão "Authorize")
                .components(new Components().addSecuritySchemes(LOGIN_BASIC,
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("basic")))
                .addSecurityItem(new SecurityRequirement().addList(LOGIN_BASIC));
    }
}
