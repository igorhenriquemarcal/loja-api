// =====================================================================
// PDV Loja - ajudantes usados por TODAS as páginas (PDV, Vendas, Estoque...)
// Cada página carrega este arquivo ANTES do seu próprio script:
//   <script src="js/comum.js"></script>
//   <script src="js/vendas.js"></script>
// =====================================================================

// nome bonito de cada forma de pagamento (o enum do Java -> texto da tela)
const NOMES_FORMAS = {
    DINHEIRO: "Dinheiro",
    CARTAO_DEBITO: "Cartão de débito",
    CARTAO_CREDITO: "Cartão de crédito",
    PIX: "PIX"
};

// atalho para pegar um elemento pelo id
function el(id) {
    return document.getElementById(id);
}

// formata número como dinheiro brasileiro: 1234.5 -> "R$ 1.234,50"
function dinheiro(valor) {
    return Number(valor ?? 0).toLocaleString("pt-BR", { style: "currency", currency: "BRL" });
}

// "2026-11-30T22:31:58.02" (como a API manda) -> "30/11/2026 22:31"
function dataHora(texto) {
    if (!texto) {
        return "—";
    }
    return new Date(texto).toLocaleString("pt-BR", { dateStyle: "short", timeStyle: "short" });
}

// "2026-12-02" (uma data SEM hora, como a API manda) -> "02/12/2026".
// cuidado: new Date("2026-12-02") entende "meia-noite em LONDRES (UTC)"; no Brasil (UTC-3)
// isso vira 01/12 às 21h e a data apareceria UM DIA ANTES. Por isso só reorganizamos o texto.
function dataCurta(texto) {
    const [ano, mes, dia] = texto.split("-");
    return `${dia}/${mes}/${ano}`;
}

// a data de hoje (com um deslocamento em dias) no formato "AAAA-MM-DD", no fuso do COMPUTADOR.
// não use new Date().toISOString(): ela usa UTC, e depois das 21h no Brasil já devolve o dia seguinte!
function dataIso(deslocamentoDias = 0) {
    const data = new Date();
    data.setDate(data.getDate() + deslocamentoDias);
    const mes = String(data.getMonth() + 1).padStart(2, "0");   // getMonth() começa em 0 (janeiro = 0)
    const dia = String(data.getDate()).padStart(2, "0");
    return `${data.getFullYear()}-${mes}-${dia}`;
}

// troca < > & " ' por códigos seguros antes de colocar texto dentro de innerHTML.
// sem isso, um nome como "<b>Ana</b>" viraria HTML de verdade na tela
function escapar(texto) {
    const div = document.createElement("div");
    div.textContent = texto ?? "";
    return div.innerHTML;
}

// lê um cookie pelo nome (ex.: o token CSRF que o servidor manda no cookie XSRF-TOKEN)
function lerCookie(nome) {
    const par = document.cookie.split("; ").find(c => c.startsWith(nome + "="));
    return par ? decodeURIComponent(par.split("=")[1]) : null;
}

// conversa com a API. Se a resposta for erro (400, 404, 409...),
// lança um Error com a mensagem que o TratadorDeErros mandou.
async function api(metodo, caminho, corpo) {
    const opcoes = { method: metodo, headers: { "Accept": "application/json" } };
    if (corpo !== undefined) {
        opcoes.headers["Content-Type"] = "application/json";
        opcoes.body = JSON.stringify(corpo);   // objeto JS -> texto JSON
    }
    // pedido que MUDA algo (POST, PUT, DELETE) leva o token anti-CSRF no cabeçalho.
    // um site malicioso não consegue ler o nosso cookie, então não tem como mandar este cabeçalho
    if (metodo !== "GET") {
        opcoes.headers["X-XSRF-TOKEN"] = lerCookie("XSRF-TOKEN") ?? "";
    }

    const resposta = await fetch(caminho, opcoes);

    // 401 = não está logado (ou a sessão expirou): volta para a tela de login
    if (resposta.status === 401) {
        location.href = "/login.html";
        throw new Error("Faça login para continuar.");
    }

    // 204 (sem conteúdo) não tem corpo para ler
    const dados = resposta.status === 204 ? null : await resposta.json().catch(() => null);

    if (!resposta.ok) {
        let mensagem = dados?.erro ?? `Erro ${resposta.status}`;
        // erros de validação vêm com "campos": junta todas as mensagens
        if (dados?.campos) {
            mensagem += " " + Object.values(dados.campos).join(" ");
        }
        throw new Error(mensagem);
    }
    return dados;
}

// atualiza a barra de paginação a partir da PaginaResponse da API.
// ids = { anterior, proxima, info }: os ids dos dois botões e do texto "Página 1 de 3"
// nomes = ["venda", "vendas"]: singular e plural para o texto do total
function atualizarPaginacao(pagina, ids, nomes) {
    el(ids.anterior).disabled = pagina.pagina === 0;
    el(ids.proxima).disabled = pagina.ultima;

    const totalPaginas = Math.max(pagina.totalPaginas, 1);   // página vazia ainda mostra "1 de 1"
    const nome = pagina.totalElementos === 1 ? nomes[0] : nomes[1];
    el(ids.info).textContent =
        `Página ${pagina.pagina + 1} de ${totalPaginas} · ${pagina.totalElementos} ${nome}`;
}

// mostra um aviso no rodapé por alguns segundos (a página precisa ter <div id="aviso">)
let temporizadorAviso;
function avisar(texto, ehErro = false) {
    const aviso = el("aviso");
    aviso.textContent = texto;
    aviso.classList.toggle("erro", ehErro);
    aviso.hidden = false;
    clearTimeout(temporizadorAviso);
    temporizadorAviso = setTimeout(() => (aviso.hidden = true), ehErro ? 6000 : 3000);
}

// ---------------------------------------------------------------------
// Quem está logado (aparece no topo de todas as páginas, com o botão Sair)
// ---------------------------------------------------------------------

const NOMES_PERFIS = { OPERADOR: "Operador", GERENTE: "Gerente" };

// fica guardado para as páginas consultarem (ex.: no próximo passo, esconder botões de gerente)
let usuarioLogado = null;

async function montarUsuarioNoTopo() {
    try {
        usuarioLogado = await api("GET", "/usuarios/eu");
    } catch (erro) {
        return;   // sem login, o api() já mandou para a tela de login
    }

    const caixa = document.createElement("div");
    caixa.className = "usuario-topo";

    const nome = document.createElement("span");
    nome.textContent = `${usuarioLogado.nome} · ${NOMES_PERFIS[usuarioLogado.perfil]}`;

    const sair = document.createElement("button");
    sair.className = "botao botao-pequeno";
    sair.textContent = "Sair";
    sair.addEventListener("click", async () => {
        try {
            await api("POST", "/logout");
        } finally {
            location.href = "/login.html?saiu";
        }
    });

    const minhaSenha = document.createElement("button");
    minhaSenha.className = "botao botao-pequeno";
    minhaSenha.textContent = "Minha senha";
    minhaSenha.addEventListener("click", abrirMinhaSenha);

    caixa.append(nome, minhaSenha, sair);
    document.querySelector(".topo").appendChild(caixa);

    // marca a página com o cargo: o CSS mostra os elementos ".so-gerente" só com "perfil-GERENTE".
    // ATENÇÃO: isto só AJUDA o usuário (esconde o que ele não pode usar).
    // quem PROTEGE de verdade é a API, que recusa com 403 mesmo se alguém mostrar o botão na marra
    document.body.classList.add(`perfil-${usuarioLogado.perfil}`);

    // onde a página quiser mostrar o nome de quem está logado (ex.: "Operador: Ana" no abrir caixa)
    for (const lugar of document.querySelectorAll(".nome-usuario")) {
        lugar.textContent = usuarioLogado.nome;
    }

    // o servidor manda para "/?semPermissao" quando alguém abre uma página que não pode
    if (new URLSearchParams(location.search).has("semPermissao")) {
        avisar("Essa página é só para gerentes.", true);
    }
}

// ---------------------------------------------------------------------
// Minha senha: a janela é criada aqui, uma vez, e vale para todas as páginas
// ---------------------------------------------------------------------

function abrirMinhaSenha() {
    let janela = el("dialogo-minha-senha");
    if (!janela) {
        janela = document.createElement("dialog");
        janela.id = "dialogo-minha-senha";
        // innerHTML aqui é seguro: é um texto FIXO, sem nada digitado pelo usuário
        janela.innerHTML = `
            <form id="form-minha-senha">
                <h2>Minha senha</h2>
                <label>Senha atual
                    <input name="senhaAtual" type="password" autocomplete="current-password" required></label>
                <label>Nova senha (mínimo 8 caracteres)
                    <input name="novaSenha" type="password" autocomplete="new-password" minlength="8" maxlength="72" required></label>
                <label>Repita a nova senha
                    <input name="confirmacao" type="password" autocomplete="new-password" required></label>
                <div class="acoes">
                    <button type="button" class="botao" id="btn-cancelar-minha-senha">Voltar</button>
                    <button type="submit" class="botao botao-principal botao-auto">Trocar senha</button>
                </div>
            </form>`;
        document.body.appendChild(janela);

        el("btn-cancelar-minha-senha").addEventListener("click", () => janela.close());
        el("form-minha-senha").addEventListener("submit", trocarMinhaSenha);
    }
    el("form-minha-senha").reset();
    janela.showModal();
    el("form-minha-senha").elements.senhaAtual.focus();
}

async function trocarMinhaSenha(evento) {
    evento.preventDefault();
    const campos = evento.target.elements;

    if (campos.novaSenha.value !== campos.confirmacao.value) {
        avisar("As duas senhas novas não são iguais.", true);
        campos.confirmacao.select();
        return;
    }
    try {
        await api("POST", "/usuarios/eu/senha", {
            senhaAtual: campos.senhaAtual.value,
            novaSenha: campos.novaSenha.value
        });
        el("dialogo-minha-senha").close();
        avisar("Senha trocada! Use a nova no próximo login.");
    } catch (erro) {
        avisar(erro.message, true);   // ex.: "A senha atual está incorreta."
        campos.senhaAtual.select();
    }
}

montarUsuarioNoTopo();
