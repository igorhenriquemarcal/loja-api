package br.com.igor.loja_api.seguranca;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import br.com.igor.loja_api.modelo.Perfil;
import br.com.igor.loja_api.modelo.Usuario;
import br.com.igor.loja_api.repositorio.UsuarioRepository;

// testa o "segurança na porta" de verdade: a aplicação inteira sobe (com H2 em memória)
// e o MockMvc faz pedidos como se fosse um navegador, mas sem servidor e sem rede
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
class SegurancaTest {

    private static final String SENHA_DA_ANA = "senha-da-ana";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private static final String SENHA_DO_CHEFE = "senha-do-chefe";

    // uma operadora e um gerente de teste (o banco em memória é o mesmo para todos os testes desta classe)
    @BeforeEach
    void criarUsuarios() {
        if (usuarioRepository.findByLogin("ana").isEmpty()) {
            usuarioRepository.save(new Usuario("ana", "Ana", passwordEncoder.encode(SENHA_DA_ANA), Perfil.OPERADOR));
        }
        if (usuarioRepository.findByLogin("chefe").isEmpty()) {
            usuarioRepository.save(new Usuario("chefe", "Chefe", passwordEncoder.encode(SENHA_DO_CHEFE), Perfil.GERENTE));
        }
    }

    private RequestPostProcessor comoOperadora() {
        return httpBasic("ana", SENHA_DA_ANA);
    }

    private RequestPostProcessor comoGerente() {
        return httpBasic("chefe", SENHA_DO_CHEFE);
    }

    // faz o que o NAVEGADOR faz: abre uma página, recebe o cookie XSRF-TOKEN...
    private Cookie pegarCookieCsrf() throws Exception {
        Cookie cookie = mvc.perform(get("/login.html")).andReturn().getResponse().getCookie("XSRF-TOKEN");
        assertNotNull(cookie, "o servidor deveria mandar o cookie XSRF-TOKEN");
        return cookie;
    }

    // ...e devolve o valor dele no cabeçalho X-XSRF-TOKEN, como o api() do comum.js
    private RequestPostProcessor comTokenCsrf() throws Exception {
        Cookie cookie = pegarCookieCsrf();
        return pedido -> {
            pedido.setCookies(cookie);
            pedido.addHeader("X-XSRF-TOKEN", cookie.getValue());
            return pedido;
        };
    }

    // ---------------------------------------------------------------------
    // sem login
    // ---------------------------------------------------------------------

    @Test
    @DisplayName("sem login, a API responde 401 em JSON")
    void apiSemLogin() throws Exception {
        mvc.perform(get("/produtos").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.erro").value("Faça login para continuar."));
    }

    @Test
    @DisplayName("sem login, abrir uma página manda para a tela de login")
    void paginaSemLogin() throws Exception {
        mvc.perform(get("/vendas.html").accept(MediaType.TEXT_HTML))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login.html"));
    }

    @Test
    @DisplayName("a tela de login abre sem login (senão ninguém entraria)")
    void telaDeLoginLiberada() throws Exception {
        mvc.perform(get("/login.html")).andExpect(status().isOk());
    }

    // ---------------------------------------------------------------------
    // login pela tela (formulário)
    // ---------------------------------------------------------------------

    @Test
    @DisplayName("login com senha certa: 204")
    void loginCerto() throws Exception {
        mvc.perform(post("/login").param("username", "ana").param("password", SENHA_DA_ANA)
                        .with(comTokenCsrf()))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("login com senha errada: 401 com mensagem")
    void loginErrado() throws Exception {
        mvc.perform(post("/login").param("username", "ana").param("password", "chute")
                        .with(comTokenCsrf()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.erro").value("Usuário ou senha inválidos."));
    }

    // ---------------------------------------------------------------------
    // CSRF
    // ---------------------------------------------------------------------

    @Test
    @WithMockUser   // finge que alguém está logado (sem precisar de senha)
    @DisplayName("logado, mas SEM o token CSRF: pedido que muda dados é recusado (403)")
    void semTokenCsrf() throws Exception {
        mvc.perform(post("/caixas").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.erro").value("Sessão desatualizada. Recarregue a página (F5) e tente de novo."));
    }

    @Test
    @WithMockUser
    @DisplayName("logado e COM o token CSRF: passa pela segurança (aqui cai na validação: 400)")
    void comTokenCsrfPassa() throws Exception {
        mvc.perform(post("/caixas").contentType(MediaType.APPLICATION_JSON).content("{}")
                        .with(comTokenCsrf()))
                .andExpect(status().isBadRequest());   // 400 = chegou no controller; não foi barrado
    }

    // ---------------------------------------------------------------------
    // HTTP Basic (curl, requisicoes.http)
    // ---------------------------------------------------------------------

    @Test
    @DisplayName("HTTP Basic: usuário e senha no cabeçalho também entram")
    void httpBasicFunciona() throws Exception {
        mvc.perform(get("/produtos").with(httpBasic("ana", SENHA_DA_ANA)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("GET /usuarios/eu mostra quem está logado, sem o hash da senha")
    void quemSouEu() throws Exception {
        mvc.perform(get("/usuarios/eu").with(httpBasic("ana", SENHA_DA_ANA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.login").value("ana"))
                .andExpect(jsonPath("$.perfil").value("OPERADOR"))
                .andExpect(jsonPath("$.senhaHash").doesNotExist());
    }

    // ---------------------------------------------------------------------
    // senhas e gerente inicial
    // ---------------------------------------------------------------------

    @Test
    @DisplayName("a senha fica guardada como hash BCrypt, nunca como foi digitada")
    void senhaCriptografada() {
        Usuario ana = usuarioRepository.findByLogin("ana").orElseThrow();

        assertNotEquals(SENHA_DA_ANA, ana.getSenhaHash());
        assertTrue(ana.getSenhaHash().startsWith("$2"));   // todo hash BCrypt começa assim
        assertTrue(passwordEncoder.matches(SENHA_DA_ANA, ana.getSenhaHash()));
    }

    @Test
    @DisplayName("na primeira vez que a API liga (banco sem usuários), o gerente é criado sozinho")
    void gerenteInicialCriado() {
        Usuario gerente = usuarioRepository.findByLogin("gerente").orElseThrow();

        assertEquals(Perfil.GERENTE, gerente.getPerfil());
    }

    // ---------------------------------------------------------------------
    // permissões por cargo: operador x gerente
    // ---------------------------------------------------------------------

    @Test
    @DisplayName("relatórios: operador recebe 403, gerente recebe 200")
    void relatoriosSoGerente() throws Exception {
        mvc.perform(get("/relatorios/vendas-por-dia").with(comoOperadora()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.erro").value("Você não tem permissão para isso. Peça a um gerente."));

        mvc.perform(get("/relatorios/vendas-por-dia").with(comoGerente()))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("operador abrindo a PÁGINA de relatórios volta para o PDV com aviso")
    void paginaDeRelatoriosOperador() throws Exception {
        mvc.perform(get("/relatorios.html").accept(MediaType.TEXT_HTML).with(comoOperadora()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/?semPermissao"));
    }

    @Test
    @DisplayName("entrada de estoque: operador 403, gerente 201")
    void entradaDeEstoqueSoGerente() throws Exception {
        String corpo = "{\"quantidade\": 1, \"motivo\": \"teste\"}";

        mvc.perform(post("/produtos/3/estoque/entradas").with(comoOperadora())
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isForbidden());

        mvc.perform(post("/produtos/3/estoque/entradas").with(comoGerente())
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("operador continua podendo VER produtos e o histórico do estoque")
    void operadorVeEstoque() throws Exception {
        mvc.perform(get("/produtos").with(comoOperadora())).andExpect(status().isOk());
        mvc.perform(get("/produtos/3/estoque/movimentacoes").with(comoOperadora())).andExpect(status().isOk());
    }

    @Test
    @DisplayName("cadastrar produto: operador 403")
    void cadastroDeProdutoSoGerente() throws Exception {
        mvc.perform(post("/produtos").with(comoOperadora())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("abrir caixa: o operador é quem está logado (não dá para abrir no nome de outro)")
    void operadorDoCaixaEhQuemLogou() throws Exception {
        mvc.perform(post("/caixas").with(comoOperadora())
                        .contentType(MediaType.APPLICATION_JSON)
                        // mesmo que alguém mande "operador", o campo nem existe mais no pedido
                        .content("{\"numero\": 7, \"valorAbertura\": 0, \"operador\": \"Outra Pessoa\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.operador").value("Ana"));
    }

    // ---------------------------------------------------------------------
    // usuários
    // ---------------------------------------------------------------------

    @Test
    @DisplayName("lista de usuários: operador 403, gerente 200; /usuarios/eu continua liberado para todos")
    void usuariosSoGerente() throws Exception {
        mvc.perform(get("/usuarios").with(comoOperadora())).andExpect(status().isForbidden());
        mvc.perform(get("/usuarios").with(comoGerente())).andExpect(status().isOk());
        mvc.perform(get("/usuarios/eu").with(comoOperadora())).andExpect(status().isOk());
    }

    @Test
    @DisplayName("operador não cadastra usuário")
    void operadorNaoCadastra() throws Exception {
        mvc.perform(post("/usuarios").with(comoOperadora()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"hacker\",\"nome\":\"X\",\"senha\":\"12345678\",\"perfil\":\"GERENTE\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("ciclo completo: gerente cadastra, o novo entra, troca a senha e a antiga para de valer")
    void cicloDoNovoUsuario() throws Exception {
        // 1. o gerente cadastra (a resposta NUNCA traz senha nem hash)
        mvc.perform(post("/usuarios").with(comoGerente()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"beto\",\"nome\":\"Beto\",\"senha\":\"senha-inicial\",\"perfil\":\"OPERADOR\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.login").value("beto"))
                .andExpect(jsonPath("$.senha").doesNotExist())
                .andExpect(jsonPath("$.senhaHash").doesNotExist());

        // 2. o Beto entra com a senha inicial
        mvc.perform(get("/usuarios/eu").with(httpBasic("beto", "senha-inicial")))
                .andExpect(status().isOk());

        // 3. o Beto troca a própria senha
        mvc.perform(post("/usuarios/eu/senha").with(httpBasic("beto", "senha-inicial"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"senhaAtual\":\"senha-inicial\",\"novaSenha\":\"senha-so-do-beto\"}"))
                .andExpect(status().isNoContent());

        // 4. a senha antiga não entra mais; a nova entra
        mvc.perform(get("/usuarios/eu").with(httpBasic("beto", "senha-inicial")))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/usuarios/eu").with(httpBasic("beto", "senha-so-do-beto")))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("usuário desativado não consegue mais entrar")
    void desativadoNaoEntra() throws Exception {
        Usuario carla = usuarioRepository.save(
                new Usuario("carla", "Carla", passwordEncoder.encode("senha-da-carla"), Perfil.OPERADOR));

        mvc.perform(put("/usuarios/" + carla.getId()).with(comoGerente()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Carla\",\"perfil\":\"OPERADOR\",\"ativo\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(false));

        mvc.perform(get("/usuarios/eu").with(httpBasic("carla", "senha-da-carla")))
                .andExpect(status().isUnauthorized());
    }

    // ---------------------------------------------------------------------
    // login de usuário desativado: mensagem clara, MAS só para quem sabe a senha
    // ---------------------------------------------------------------------

    private void criarDesativada(String login, String senha) {
        if (usuarioRepository.findByLogin(login).isEmpty()) {
            Usuario usuario = new Usuario(login, "Desativada", passwordEncoder.encode(senha), Perfil.OPERADOR);
            usuario.desativar();
            usuarioRepository.save(usuario);
        }
    }

    @Test
    @DisplayName("desativado com a senha CERTA: avisa que está desativado e manda procurar o suporte")
    void loginDesativadoSenhaCerta() throws Exception {
        criarDesativada("dora", "senha-da-dora");

        mvc.perform(post("/login").param("username", "dora").param("password", "senha-da-dora")
                        .with(comTokenCsrf()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.erro").value("Usuário desativado. Entre em contato com o suporte."));
    }

    @Test
    @DisplayName("desativado com a senha ERRADA: a mesma mensagem genérica (não revela que a conta existe)")
    void loginDesativadoSenhaErrada() throws Exception {
        criarDesativada("dora", "senha-da-dora");

        mvc.perform(post("/login").param("username", "dora").param("password", "chute")
                        .with(comTokenCsrf()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.erro").value("Usuário ou senha inválidos."));
    }

    // ---------------------------------------------------------------------
    // documentação da API (Swagger / OpenAPI)
    // ---------------------------------------------------------------------

    @Test
    @DisplayName("documentação: gerente vê o JSON OpenAPI com título, grupos e endpoints; operador 403; sem login 401")
    void documentacaoDaApi() throws Exception {
        mvc.perform(get("/v3/api-docs").with(comoGerente()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("PDV Loja - API"))
                .andExpect(jsonPath("$.tags[?(@.name == 'Vendas')]").exists())
                .andExpect(jsonPath("$.paths['/vendas/{id}/cancelar'].post.summary").exists())
                .andExpect(jsonPath("$.components.securitySchemes.loginBasic.scheme").value("basic"));

        mvc.perform(get("/v3/api-docs").with(comoOperadora())).andExpect(status().isForbidden());
        mvc.perform(get("/v3/api-docs").accept(MediaType.APPLICATION_JSON)).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("usuário que nem existe: a mesma mensagem genérica")
    void loginUsuarioInexistente() throws Exception {
        mvc.perform(post("/login").param("username", "fantasma").param("password", "qualquer")
                        .with(comTokenCsrf()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.erro").value("Usuário ou senha inválidos."));
    }
}
