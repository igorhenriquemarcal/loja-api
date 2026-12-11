package br.com.igor.loja_api.seguranca;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AccountStatusUserDetailsChecker;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.filter.OncePerRequestFilter;

// as regras do "segurança na porta"
@Configuration
public class SegurancaConfig {

    // BCrypt: o embaralhador de senhas. Cada senha ganha um "sal" aleatório,
    // então duas pessoas com a mesma senha têm hashes diferentes no banco
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // quem confere usuário + senha no login.
    // o padrão do Spring confere "está desativado?" ANTES da senha. Aí, com QUALQUER senha,
    // dava para descobrir que a conta "ana" existe (e está desativada): é a "enumeração de usuários".
    // invertemos a ordem: 1º a senha; só se ela estiver CERTA conferimos se a conta está ativa.
    // assim a mensagem "usuário desativado" só aparece para quem já sabe a senha
    @Bean
    public AuthenticationProvider conferirLogin(UsuarioDetailsService usuarioDetailsService,
                                                PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provedor = new DaoAuthenticationProvider(usuarioDetailsService);
        provedor.setPasswordEncoder(passwordEncoder);
        provedor.setPreAuthenticationChecks(usuario -> { });   // antes da senha: nada
        provedor.setPostAuthenticationChecks(new AccountStatusUserDetailsChecker());   // depois: ativo? bloqueado?
        return provedor;
    }

    @Bean
    public SecurityFilterChain regras(HttpSecurity http) throws Exception {
        http
            // 1. QUEM pode entrar ONDE. O Spring lê de cima para baixo e usa a PRIMEIRA regra que bater,
            //    por isso as mais específicas vêm antes e o "anyRequest" fica por último
            .authorizeHttpRequests(regras -> regras
                    // a tela de login (e o que ela usa) precisa abrir sem login, senão ninguém entra
                    .requestMatchers("/login.html", "/js/login.js", "/css/**", "/favicon.ico", "/error").permitAll()

                    // relatórios (a página e a API): só gerente
                    .requestMatchers("/relatorios.html", "/relatorios/**").hasRole("GERENTE")

                    // Swagger (documentação da API): ferramenta técnica, só gerente
                    .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").hasRole("GERENTE")

                    // usuários: "quem sou eu" e "trocar a minha senha" valem para todos...
                    .requestMatchers("/usuarios/eu", "/usuarios/eu/**").authenticated()
                    // ...o resto (listar, cadastrar, editar, redefinir senha de outro) só gerente.
                    // a ordem importa: se esta regra viesse antes, ela "pegaria" o /usuarios/eu também
                    .requestMatchers("/usuarios.html", "/usuarios", "/usuarios/**").hasRole("GERENTE")

                    // mexer no estoque e no cadastro de produtos: só gerente
                    // (ver produtos e histórico continua liberado: são GET)
                    .requestMatchers(HttpMethod.POST, "/produtos/*/estoque/**").hasRole("GERENTE")
                    .requestMatchers(HttpMethod.POST, "/produtos").hasRole("GERENTE")
                    .requestMatchers(HttpMethod.PUT, "/produtos/**").hasRole("GERENTE")
                    .requestMatchers(HttpMethod.DELETE, "/produtos/**").hasRole("GERENTE")

                    // todo o resto: qualquer um logado (operador ou gerente).
                    // o ESTORNO de venda finalizada depende do status da venda, então quem confere é o VendaService
                    .anyRequest().authenticated())

            // 2. LOGIN pela tela (login.html manda usuário e senha para POST /login)
            .formLogin(login -> login
                    .loginPage("/login.html")
                    .loginProcessingUrl("/login")
                    // a tela usa fetch: em vez de "redirecionar", respondemos só com o código
                    .successHandler((pedido, resposta, autenticacao) -> resposta.setStatus(204))
                    // DisabledException = senha certa, mas o gerente desativou a conta
                    .failureHandler((pedido, resposta, erro) -> {
                        if (erro instanceof DisabledException) {
                            responderJson(resposta, 403, "Usuário desativado. Entre em contato com o suporte.");
                        } else {
                            responderJson(resposta, 401, "Usuário ou senha inválidos.");
                        }
                    })
                    .permitAll())

            // 3. LOGIN "por cabeçalho" (HTTP Basic): para ferramentas como curl e o requisicoes.http
            .httpBasic(Customizer.withDefaults())

            // 4. SAIR: POST /logout apaga a sessão
            .logout(sair -> sair
                    .logoutUrl("/logout")
                    .logoutSuccessHandler((pedido, resposta, autenticacao) -> resposta.setStatus(204)))

            // 5. CSRF: protege contra um site malicioso usar a SUA sessão aberta para mandar pedidos.
            // spa() = o jeito para páginas com fetch: o token vai num cookie (XSRF-TOKEN) que o JS lê
            // e devolve no cabeçalho X-XSRF-TOKEN. Um site de fora não consegue ler esse cookie.
            // quem usa HTTP Basic (manda a senha em todo pedido) não depende de sessão, então fica de fora
            .csrf(csrf -> csrf
                    .spa()
                    .ignoringRequestMatchers(pedido -> pedido.getHeader("Authorization") != null))
            .addFilterAfter(new GravarCookieCsrf(), CsrfFilter.class)

            .exceptionHandling(excecoes -> excecoes
                    // 6. NÃO LOGADO (401): página -> tela de login; fetch/API -> JSON
                    .authenticationEntryPoint((pedido, resposta, erro) -> {
                        if (pediuPagina(pedido)) {
                            resposta.sendRedirect("/login.html");
                        } else {
                            responderJson(resposta, 401, "Faça login para continuar.");
                        }
                    })
                    // 7. LOGADO, MAS SEM PERMISSÃO (403): página -> volta para o PDV com aviso; fetch/API -> JSON.
                    // token CSRF errado também cai aqui (é um "acesso negado"), mas com outra explicação
                    .accessDeniedHandler((pedido, resposta, erro) -> {
                        if (erro instanceof CsrfException) {
                            responderJson(resposta, 403, "Sessão desatualizada. Recarregue a página (F5) e tente de novo.");
                        } else if (pediuPagina(pedido)) {
                            resposta.sendRedirect("/?semPermissao");
                        } else {
                            responderJson(resposta, 403, "Você não tem permissão para isso. Peça a um gerente.");
                        }
                    }));

        return http.build();
    }

    // o navegador, ao ABRIR uma página, manda "Accept: text/html"; o fetch manda "application/json" ou "*/*"
    private static boolean pediuPagina(HttpServletRequest pedido) {
        String aceita = pedido.getHeader("Accept");
        return aceita != null && aceita.contains(MediaType.TEXT_HTML_VALUE);
    }

    private static void responderJson(HttpServletResponse resposta, int status, String mensagem) throws IOException {
        resposta.setStatus(status);
        resposta.setContentType("application/json;charset=UTF-8");
        resposta.getWriter().write("{\"erro\":\"" + mensagem + "\"}");
    }

    // o token CSRF é "preguiçoso": só é criado quando alguém precisa dele.
    // este filtro o pede em TODA resposta, para o cookie XSRF-TOKEN sempre chegar ao navegador
    // (inclusive na tela de login, antes do primeiro POST)
    private static class GravarCookieCsrf extends OncePerRequestFilter {
        @Override
        protected void doFilterInternal(HttpServletRequest pedido, HttpServletResponse resposta, FilterChain cadeia)
                throws ServletException, IOException {
            CsrfToken token = (CsrfToken) pedido.getAttribute(CsrfToken.class.getName());
            if (token != null) {
                token.getToken();
            }
            cadeia.doFilter(pedido, resposta);
        }
    }
}
