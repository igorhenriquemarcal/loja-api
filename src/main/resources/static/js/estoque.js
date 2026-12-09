// =====================================================================
// PDV Loja - estoque (estoque.html)
// usa os ajudantes do comum.js: el, dinheiro, dataHora, api, avisar, atualizarPaginacao
// =====================================================================

const POR_PAGINA = 20;
const POR_PAGINA_HISTORICO = 10;
const ESTOQUE_BAIXO = 5;   // a partir daqui (para baixo) o número fica destacado

const NOMES_TIPOS = {
    ENTRADA: "Entrada",
    AJUSTE: "Ajuste",
    VENDA: "Venda",
    ESTORNO_VENDA: "Estorno"
};

// o que a página precisa lembrar
const tela = {
    pagina: 0,
    ultima: true,
    produto: null,          // o produto da janela aberta (movimento ou histórico)
    tipoMovimento: null,    // "ENTRADA" ou "AJUSTE"
    paginaHistorico: 0,
    ultimaHistorico: true
};

// ---------------------------------------------------------------------
// Lista de produtos
// ---------------------------------------------------------------------

function montarUrl() {
    const campos = el("form-busca").elements;
    const parametros = new URLSearchParams();
    const nome = campos.nome.value.trim();
    if (nome !== "") {
        parametros.set("nome", nome);
    }
    parametros.set("sort", campos.ordem.value);   // ex.: "estoque,asc"
    parametros.set("page", tela.pagina);
    parametros.set("size", POR_PAGINA);
    return "/produtos?" + parametros.toString();
}

async function carregar() {
    try {
        mostrarLista(await api("GET", montarUrl()));
    } catch (erro) {
        avisar(erro.message, true);
    }
}

function mostrarLista(pagina) {
    const corpo = el("lista-produtos");
    corpo.innerHTML = "";

    for (const produto of pagina.conteudo) {
        const linha = document.createElement("tr");

        for (const [texto, classe] of [
            [produto.codigo, "numero"],
            [produto.nome, ""],
            [produto.codigoBarras ?? "—", "texto-fraco"],
            [dinheiro(produto.preco), "numero"]
        ]) {
            const celula = document.createElement("td");
            celula.textContent = texto;
            celula.className = classe;
            linha.appendChild(celula);
        }

        // estoque: vermelho se zerado, amarelo se baixo
        const celulaEstoque = document.createElement("td");
        celulaEstoque.className = "numero";
        const numero = document.createElement("span");
        numero.textContent = produto.estoque;
        if (produto.estoque === 0) {
            numero.className = "estoque estoque-zerado";
            numero.title = "Sem estoque";
        } else if (produto.estoque <= ESTOQUE_BAIXO) {
            numero.className = "estoque estoque-baixo";
            numero.title = "Estoque baixo";
        }
        celulaEstoque.appendChild(numero);
        linha.appendChild(celulaEstoque);

        // os três botões de ação (Entrada e Ajuste só aparecem para o gerente: classe "so-gerente")
        const celulaAcoes = document.createElement("td");
        celulaAcoes.className = "acoes-linha";
        for (const [rotulo, acao, soGerente] of [
            ["Entrada", () => abrirMovimento(produto, "ENTRADA"), true],
            ["Ajuste", () => abrirMovimento(produto, "AJUSTE"), true],
            ["Histórico", () => abrirHistorico(produto), false]
        ]) {
            const botao = document.createElement("button");
            botao.className = "botao botao-pequeno" + (soGerente ? " so-gerente" : "");
            botao.textContent = rotulo;
            botao.addEventListener("click", acao);
            celulaAcoes.appendChild(botao);
        }
        linha.appendChild(celulaAcoes);

        corpo.appendChild(linha);
    }

    el("produtos-vazio").hidden = pagina.totalElementos > 0;
    tela.pagina = pagina.pagina;
    tela.ultima = pagina.ultima;
    atualizarPaginacao(pagina, { anterior: "btn-anterior", proxima: "btn-proxima", info: "info-pagina" },
        ["produto", "produtos"]);
}

el("form-busca").addEventListener("submit", (evento) => {
    evento.preventDefault();
    tela.pagina = 0;
    carregar();
});

// mudar a ordem já busca de novo (não precisa clicar em Buscar)
el("form-busca").elements.ordem.addEventListener("change", () => {
    tela.pagina = 0;
    carregar();
});

el("btn-limpar").addEventListener("click", () => {
    el("form-busca").reset();
    tela.pagina = 0;
    carregar();
});

el("btn-anterior").addEventListener("click", () => {
    if (tela.pagina > 0) {
        tela.pagina--;
        carregar();
    }
});

el("btn-proxima").addEventListener("click", () => {
    if (!tela.ultima) {
        tela.pagina++;
        carregar();
    }
});

// ---------------------------------------------------------------------
// Entrada e ajuste (a mesma janela serve para os dois)
// ---------------------------------------------------------------------

const MOVIMENTOS = {
    ENTRADA: {
        titulo: "Entrada",
        explicacao: "Mercadoria que chegou (ex.: do fornecedor). Informe QUANTAS unidades chegaram.",
        rotulo: "Quantidade que chegou",
        minimo: 1,
        caminho: "entradas",
        campo: "quantidade"            // nome do campo no JSON da API
    },
    AJUSTE: {
        titulo: "Ajuste (inventário)",
        explicacao: "Conte a prateleira e informe QUANTO TEM. O sistema calcula a diferença.",
        rotulo: "Quantidade contada",
        minimo: 0,
        caminho: "ajustes",
        campo: "quantidadeContada"
    }
};

function abrirMovimento(produto, tipo) {
    tela.produto = produto;
    tela.tipoMovimento = tipo;
    const textos = MOVIMENTOS[tipo];
    const formulario = el("form-movimento");

    formulario.reset();
    formulario.elements.quantidade.min = textos.minimo;
    el("titulo-movimento").textContent = `${textos.titulo} · ${produto.nome}`;
    el("explicacao-movimento").textContent = `${textos.explicacao} No sistema agora: ${produto.estoque}.`;
    el("rotulo-quantidade").textContent = textos.rotulo;
    el("dialogo-movimento").showModal();
    formulario.elements.quantidade.focus();
}

el("btn-cancelar-movimento").addEventListener("click", () => el("dialogo-movimento").close());

el("form-movimento").addEventListener("submit", async (evento) => {
    evento.preventDefault();
    const campos = evento.target.elements;
    const textos = MOVIMENTOS[tela.tipoMovimento];
    const produto = tela.produto;

    // { quantidade: 10, motivo: "..." } ou { quantidadeContada: 45, motivo: "..." }
    const corpo = {
        [textos.campo]: Number(campos.quantidade.value),
        motivo: campos.motivo.value
    };

    try {
        const movimento = await api("POST", `/produtos/${produto.codigo}/estoque/${textos.caminho}`, corpo);
        el("dialogo-movimento").close();
        const sinal = movimento.quantidade > 0 ? "+" : "";
        avisar(`${produto.nome}: ${movimento.estoqueAnterior} → ${movimento.estoqueNovo} `
            + `(${sinal}${movimento.quantidade})`);
        carregar();   // atualiza o número na lista
    } catch (erro) {
        avisar(erro.message, true);   // ex.: "o estoque já é 47: nada para ajustar"
        campos.quantidade.select();
    }
});

// ---------------------------------------------------------------------
// Histórico
// ---------------------------------------------------------------------

function abrirHistorico(produto) {
    tela.produto = produto;
    tela.paginaHistorico = 0;
    el("titulo-historico").textContent = `Histórico · ${produto.nome}`;
    carregarHistorico().then(() => el("dialogo-historico").showModal());
}

async function carregarHistorico() {
    const url = `/produtos/${tela.produto.codigo}/estoque/movimentacoes`
        + `?page=${tela.paginaHistorico}&size=${POR_PAGINA_HISTORICO}`;
    try {
        mostrarHistorico(await api("GET", url));
    } catch (erro) {
        avisar(erro.message, true);
    }
}

function mostrarHistorico(pagina) {
    const corpo = el("lista-historico");
    corpo.innerHTML = "";

    for (const m of pagina.conteudo) {
        const linha = document.createElement("tr");

        const celulaData = document.createElement("td");
        celulaData.textContent = dataHora(m.dataHora);
        linha.appendChild(celulaData);

        const celulaTipo = document.createElement("td");
        const etiqueta = document.createElement("span");
        etiqueta.className = `status tipo-${m.tipo}`;
        etiqueta.textContent = NOMES_TIPOS[m.tipo];
        celulaTipo.appendChild(etiqueta);
        linha.appendChild(celulaTipo);

        const celulaQtd = document.createElement("td");
        celulaQtd.className = "numero " + (m.quantidade > 0 ? "sobra" : "falta");
        celulaQtd.textContent = (m.quantidade > 0 ? "+" : "") + m.quantidade;
        linha.appendChild(celulaQtd);

        const celulaAntesDepois = document.createElement("td");
        celulaAntesDepois.className = "numero";
        celulaAntesDepois.textContent = `${m.estoqueAnterior} → ${m.estoqueNovo}`;
        linha.appendChild(celulaAntesDepois);

        const celulaMotivo = document.createElement("td");
        celulaMotivo.textContent = m.motivo;
        linha.appendChild(celulaMotivo);

        corpo.appendChild(linha);
    }

    el("historico-vazio").hidden = pagina.totalElementos > 0;
    tela.paginaHistorico = pagina.pagina;
    tela.ultimaHistorico = pagina.ultima;
    atualizarPaginacao(pagina,
        { anterior: "btn-historico-anterior", proxima: "btn-historico-proxima", info: "info-historico" },
        ["movimentação", "movimentações"]);
}

el("btn-historico-anterior").addEventListener("click", () => {
    if (tela.paginaHistorico > 0) {
        tela.paginaHistorico--;
        carregarHistorico();
    }
});

el("btn-historico-proxima").addEventListener("click", () => {
    if (!tela.ultimaHistorico) {
        tela.paginaHistorico++;
        carregarHistorico();
    }
});

el("btn-fechar-historico").addEventListener("click", () => el("dialogo-historico").close());

// ---------------------------------------------------------------------
// Começa aqui
// ---------------------------------------------------------------------
carregar();
