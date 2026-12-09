package br.com.igor.loja_api.seguranca;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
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

    @Bean
    public SecurityFilterChain regras(HttpSecurity http) throws Exception {
        http
            // 1. QUEM pode entrar ONDE
            .authorizeHttpRequests(regras -> regras
                    // a tela de login (e o que ela usa) precisa abrir sem login, senão ninguém entra
                    .requestMatchers("/login.html", "/js/login.js", "/css/**", "/favicon.ico", "/error").permitAll()
                    // todo o resto: só logado (as permissões por cargo vêm no próximo passo)
                    .anyRequest().authenticated())

            // 2. LOGIN pela tela (login.html manda usuário e senha para POST /login)
            .formLogin(login -> login
                    .loginPage("/login.html")
                    .loginProcessingUrl("/login")
                    // a tela usa fetch: em vez de "redirecionar", respondemos só com o código
                    .successHandler((pedido, resposta, autenticacao) -> resposta.setStatus(204))
                    .failureHandler((pedido, resposta, erro) ->
                            responderJson(resposta, 401, "Usuário ou senha inválidos."))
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

            // 6. NÃO LOGADO: página -> manda para a tela de login; fetch/API -> 401 em JSON
            .exceptionHandling(excecoes -> excecoes
                    .authenticationEntryPoint((pedido, resposta, erro) -> {
                        if (pediuPagina(pedido)) {
                            resposta.sendRedirect("/login.html");
                        } else {
                            responderJson(resposta, 401, "Faça login para continuar.");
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
