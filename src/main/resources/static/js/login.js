// =====================================================================
// PDV Loja - tela de login (login.html)
// Este arquivo NÃO usa o comum.js: o comum.js já pergunta "quem está logado?",
// e aqui ainda não tem ninguém logado.
// =====================================================================

// lê um cookie pelo nome (o servidor manda o token CSRF no cookie XSRF-TOKEN)
function lerCookie(nome) {
    const par = document.cookie.split("; ").find(c => c.startsWith(nome + "="));
    return par ? decodeURIComponent(par.split("=")[1]) : null;
}

// mensagem no topo do cartão: "?saiu" depois do Sair
const parametros = new URLSearchParams(location.search);
if (parametros.has("saiu")) {
    const mensagem = document.getElementById("mensagem-login");
    mensagem.textContent = "Você saiu do PDV.";
    mensagem.hidden = false;
}

document.getElementById("form-login").addEventListener("submit", async (evento) => {
    evento.preventDefault();
    const campos = evento.target.elements;

    // o Spring Security espera os campos "username" e "password" no formato de formulário
    const resposta = await fetch("/login", {
        method: "POST",
        headers: {
            "Content-Type": "application/x-www-form-urlencoded",
            "X-XSRF-TOKEN": lerCookie("XSRF-TOKEN") ?? ""   // o "crachá" anti-CSRF
        },
        body: new URLSearchParams({ username: campos.username.value, password: campos.password.value })
    });

    if (resposta.status === 204) {
        location.href = "/";   // entrou: vai para o PDV
        return;
    }

    const dados = await resposta.json().catch(() => null);
    const aviso = document.getElementById("aviso");
    aviso.textContent = dados?.erro ?? "Não foi possível entrar (erro " + resposta.status + ").";
    aviso.hidden = false;
    campos.password.select();   // a senha fica selecionada para digitar de novo
});
