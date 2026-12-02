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

// conversa com a API. Se a resposta for erro (400, 404, 409...),
// lança um Error com a mensagem que o TratadorDeErros mandou.
async function api(metodo, caminho, corpo) {
    const opcoes = { method: metodo, headers: {} };
    if (corpo !== undefined) {
        opcoes.headers["Content-Type"] = "application/json";
        opcoes.body = JSON.stringify(corpo);   // objeto JS -> texto JSON
    }

    const resposta = await fetch(caminho, opcoes);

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
