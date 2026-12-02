// =====================================================================
// PDV Loja - relatórios (relatorios.html)
// usa os ajudantes do comum.js: el, dinheiro, dataCurta, dataIso, api, avisar
// =====================================================================

const formulario = el("form-periodo");

// ---------------------------------------------------------------------
// Busca: as duas consultas AO MESMO TEMPO
// ---------------------------------------------------------------------

async function carregar() {
    const campos = formulario.elements;
    const periodo = new URLSearchParams({ inicio: campos.inicio.value, fim: campos.fim.value });
    const comLimite = new URLSearchParams({
        inicio: campos.inicio.value,
        fim: campos.fim.value,
        limite: campos.limite.value
    });

    try {
        // Promise.all: dispara os dois pedidos juntos e espera os DOIS voltarem.
        // um depois do outro levaria o tempo dos dois somados; assim leva só o do mais lento
        const [relatorio, ranking] = await Promise.all([
            api("GET", `/relatorios/vendas-por-dia?${periodo}`),
            api("GET", `/relatorios/produtos-mais-vendidos?${comLimite}`)
        ]);
        mostrarResumo(relatorio);
        mostrarDias(relatorio);
        mostrarRanking(ranking);
    } catch (erro) {
        // se UM dos dois der erro (ex.: data final antes da inicial), cai aqui
        avisar(erro.message, true);
    }
}

// ---------------------------------------------------------------------
// Desenho
// ---------------------------------------------------------------------

function mostrarResumo(relatorio) {
    const total = Number(relatorio.total);
    const quantidade = relatorio.quantidadeVendas;

    el("card-quantidade").textContent = quantidade;
    el("card-total").textContent = dinheiro(total);
    el("card-descontos").textContent = dinheiro(relatorio.descontos);
    // ticket médio: sem vendas, mostra zero (dividir por zero daria NaN, "Not a Number")
    el("card-ticket").textContent = dinheiro(quantidade > 0 ? total / quantidade : 0);
}

function mostrarDias(relatorio) {
    const corpo = el("lista-dias");
    corpo.innerHTML = "";

    // a barra mais comprida é a do dia que mais vendeu; as outras são proporcionais a ela
    const maior = Math.max(...relatorio.dias.map(d => Number(d.total)), 0);

    for (const dia of relatorio.dias) {
        const linha = document.createElement("tr");
        for (const [texto, classe] of [
            [dataCurta(dia.dia), ""],
            [dia.quantidadeVendas, "numero"],
            [Number(dia.descontos) > 0 ? dinheiro(dia.descontos) : "—", "numero"],
            [dinheiro(dia.total), "numero"]
        ]) {
            const celula = document.createElement("td");
            celula.textContent = texto;
            celula.className = classe;
            linha.appendChild(celula);
        }

        // a "barra": uma div cuja LARGURA é a porcentagem do maior dia
        const celulaBarra = document.createElement("td");
        celulaBarra.className = "coluna-barra";
        const barra = document.createElement("div");
        barra.className = "barra";
        const porcentagem = maior > 0 ? (Number(dia.total) / maior) * 100 : 0;
        barra.style.width = `${porcentagem}%`;
        barra.title = dinheiro(dia.total);
        celulaBarra.appendChild(barra);
        linha.appendChild(celulaBarra);

        corpo.appendChild(linha);
    }

    el("dias-vazio").hidden = relatorio.dias.length > 0;
}

function mostrarRanking(ranking) {
    const corpo = el("lista-ranking");
    corpo.innerHTML = "";

    ranking.forEach((produto, indice) => {
        const linha = document.createElement("tr");
        for (const [texto, classe] of [
            [`${indice + 1}º`, "numero"],
            [produto.nome, ""],
            [produto.quantidadeVendida, "numero"],
            [dinheiro(produto.valorVendido), "numero"]
        ]) {
            const celula = document.createElement("td");
            celula.textContent = texto;
            celula.className = classe;
            linha.appendChild(celula);
        }
        corpo.appendChild(linha);
    });

    el("ranking-vazio").hidden = ranking.length > 0;
}

// ---------------------------------------------------------------------
// Período e atalhos
// ---------------------------------------------------------------------

function definirPeriodo(inicio, fim) {
    formulario.elements.inicio.value = inicio;
    formulario.elements.fim.value = fim;
    carregar();
}

for (const botao of document.querySelectorAll("[data-dias]")) {
    botao.addEventListener("click", () => {
        const dias = botao.dataset.dias;
        if (dias === "mes") {
            const hoje = dataIso();
            definirPeriodo(hoje.slice(0, 8) + "01", hoje);   // "2026-12-" + "01" = dia 1 deste mês
        } else {
            definirPeriodo(dataIso(-Number(dias)), dataIso());
        }
    });
}

formulario.addEventListener("submit", (evento) => {
    evento.preventDefault();
    carregar();
});

// mudar o "Top N" já atualiza
formulario.elements.limite.addEventListener("change", carregar);

// ---------------------------------------------------------------------
// Começa aqui: últimos 30 dias
// ---------------------------------------------------------------------
definirPeriodo(dataIso(-29), dataIso());
