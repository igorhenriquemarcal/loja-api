// =====================================================================
// PDV Loja - consulta de vendas (vendas.html)
// usa os ajudantes do comum.js: el, dinheiro, dataHora, escapar, api, avisar
// =====================================================================

const NOMES_STATUS = {
    ABERTA: "Aberta",
    FINALIZADA: "Finalizada",
    CANCELADA: "Cancelada"
};

// o que a página precisa lembrar
const consulta = {
    pagina: 0,          // a página atual (a API começa em 0)
    ultima: true,
    vendaAberta: null   // a venda mostrada na janela de detalhes
};

// ---------------------------------------------------------------------
// Lista
// ---------------------------------------------------------------------

// monta a URL com os filtros preenchidos.
// URLSearchParams cuida dos "?" e "&" e codifica os valores (espaço, acento...)
function montarUrl() {
    const campos = el("form-filtros").elements;
    const parametros = new URLSearchParams();

    for (const nome of ["caixaId", "status", "inicio", "fim"]) {
        const valor = campos[nome].value.trim();
        if (valor !== "") {          // campo vazio = não filtra (nem manda para a API)
            parametros.set(nome, valor);
        }
    }
    parametros.set("page", consulta.pagina);
    parametros.set("size", el("campo-tamanho").value);   // "Por página"

    return "/vendas?" + parametros.toString();   // ex.: /vendas?status=FINALIZADA&page=0&size=20
}

async function carregar() {
    try {
        const pagina = await api("GET", montarUrl());
        mostrarLista(pagina);
    } catch (erro) {
        avisar(erro.message, true);   // ex.: data final antes da inicial
    }
}

// desenha a tabela e a paginação a partir da PaginaResponse da API
function mostrarLista(pagina) {
    const corpo = el("lista-vendas");
    corpo.innerHTML = "";

    for (const venda of pagina.conteudo) {
        const linha = document.createElement("tr");
        linha.className = "linha-clicavel";

        const colunas = [
            [venda.id, ""],
            [dataHora(venda.dataHora), ""],
            [venda.caixaId, "numero"],
            [null, ""],   // status: preenchido abaixo com a "etiqueta" colorida
            [venda.quantidadeItens, "numero"],
            [Number(venda.desconto) > 0 ? dinheiro(venda.desconto) : "—", "numero"],
            [dinheiro(venda.total), "numero"]
        ];
        for (const [texto, classe] of colunas) {
            const celula = document.createElement("td");
            celula.className = classe;
            if (texto !== null) {
                celula.textContent = texto;
            }
            linha.appendChild(celula);
        }

        // etiqueta do status (a classe muda a cor: status-FINALIZADA, status-CANCELADA...)
        const etiqueta = document.createElement("span");
        etiqueta.className = `status status-${venda.status}`;
        etiqueta.textContent = NOMES_STATUS[venda.status];
        linha.children[3].appendChild(etiqueta);

        // botão "Ver" (dá para usar com Tab + Enter, sem mouse)
        const celulaBotao = document.createElement("td");
        const botao = document.createElement("button");
        botao.className = "botao botao-pequeno";
        botao.textContent = "Ver";
        botao.addEventListener("click", (evento) => {
            evento.stopPropagation();   // não deixa o clique "subir" e abrir a janela duas vezes
            abrirDetalhes(venda.id);
        });
        celulaBotao.appendChild(botao);
        linha.appendChild(celulaBotao);

        // clicar em qualquer lugar da linha também abre
        linha.addEventListener("click", () => abrirDetalhes(venda.id));
        corpo.appendChild(linha);
    }

    el("vendas-vazio").hidden = pagina.totalElementos > 0;

    // paginação
    consulta.pagina = pagina.pagina;
    consulta.ultima = pagina.ultima;
    el("btn-anterior").disabled = pagina.pagina === 0;
    el("btn-proxima").disabled = pagina.ultima;
    const totalPaginas = Math.max(pagina.totalPaginas, 1);
    const plural = pagina.totalElementos === 1 ? "venda" : "vendas";
    el("info-pagina").textContent =
        `Página ${pagina.pagina + 1} de ${totalPaginas} · ${pagina.totalElementos} ${plural}`;
}

// filtrar sempre volta para a primeira página
el("form-filtros").addEventListener("submit", (evento) => {
    evento.preventDefault();
    consulta.pagina = 0;
    carregar();
});

el("btn-limpar").addEventListener("click", () => {
    el("form-filtros").reset();
    consulta.pagina = 0;
    carregar();
});

// mudou quantos por página: volta para a primeira
el("campo-tamanho").addEventListener("change", () => {
    consulta.pagina = 0;
    carregar();
});

el("btn-anterior").addEventListener("click", () => {
    if (consulta.pagina > 0) {
        consulta.pagina--;
        carregar();
    }
});

el("btn-proxima").addEventListener("click", () => {
    if (!consulta.ultima) {
        consulta.pagina++;
        carregar();
    }
});

// ---------------------------------------------------------------------
// Detalhes e cancelamento
// ---------------------------------------------------------------------

async function abrirDetalhes(id) {
    try {
        const venda = await api("GET", `/vendas/${id}`);
        mostrarDetalhes(venda);
        el("dialogo-venda").showModal();
    } catch (erro) {
        avisar(erro.message, true);
    }
}

function mostrarDetalhes(venda) {
    consulta.vendaAberta = venda;

    el("titulo-venda").textContent = `Venda nº ${venda.id} · ${NOMES_STATUS[venda.status]}`;

    let info = `Caixa ${venda.caixaId} · aberta em ${dataHora(venda.dataHora)}`;
    if (venda.dataHoraFinalizacao) {
        info += ` · finalizada em ${dataHora(venda.dataHoraFinalizacao)}`;
    }
    if (venda.dataHoraCancelamento) {
        info += ` · cancelada em ${dataHora(venda.dataHoraCancelamento)}`;
    }
    el("info-venda").textContent = info;

    const corpo = el("detalhe-itens");
    corpo.innerHTML = "";
    for (const item of venda.itens) {
        const linha = document.createElement("tr");
        for (const [texto, classe] of [
            [item.nomeProduto, ""],
            [item.quantidade, "numero"],
            [dinheiro(item.precoUnitario), "numero"],
            [dinheiro(item.subtotal), "numero"]
        ]) {
            const celula = document.createElement("td");
            celula.textContent = texto;
            celula.className = classe;
            linha.appendChild(celula);
        }
        corpo.appendChild(linha);
    }

    el("detalhe-subtotal").textContent = dinheiro(venda.subtotal);
    el("detalhe-desconto").textContent = "− " + dinheiro(venda.desconto);
    el("detalhe-total").textContent = dinheiro(venda.total);
    el("detalhe-pago").textContent = dinheiro(venda.totalPago);
    el("detalhe-troco").textContent = dinheiro(venda.troco);

    const lista = el("detalhe-pagamentos");
    lista.innerHTML = "";
    for (const pagamento of venda.pagamentos) {
        const item = document.createElement("li");
        item.textContent = `${NOMES_FORMAS[pagamento.forma]} · ${dinheiro(pagamento.valor)}`;
        lista.appendChild(item);
    }

    // só venda FINALIZADA pode ser estornada por aqui
    // (venda ABERTA é cancelada lá no PDV, pelo operador que está com ela)
    el("btn-cancelar-finalizada").hidden = venda.status !== "FINALIZADA";
}

el("btn-fechar-detalhes").addEventListener("click", () => el("dialogo-venda").close());

el("btn-cancelar-finalizada").addEventListener("click", async () => {
    const venda = consulta.vendaAberta;
    const pergunta = `Cancelar a venda nº ${venda.id} (${dinheiro(venda.total)})?\n\n`
        + "Os produtos voltam para o estoque e o dinheiro pago em espécie sai da gaveta.";
    if (!confirm(pergunta)) {
        return;
    }
    try {
        const cancelada = await api("POST", `/vendas/${venda.id}/cancelar`);
        mostrarDetalhes(cancelada);   // a janela continua aberta, agora mostrando "Cancelada"
        avisar(`Venda nº ${venda.id} cancelada.`);
        carregar();                   // atualiza a lista atrás da janela
    } catch (erro) {
        // ex.: "venda de um caixa já fechado" ou "a gaveta só tem R$ ..."
        avisar(erro.message, true);
    }
});

// ---------------------------------------------------------------------
// Começa aqui
// ---------------------------------------------------------------------
carregar();
