// =====================================================================
// PDV Loja - tela do caixa
// Esta página é o "salão" do restaurante: mostra as coisas ao cliente e
// leva os pedidos ao garçom (a API) usando fetch.
// =====================================================================

// guarda o que a tela precisa lembrar enquanto está aberta
const estado = {
    caixa: null   // o turno de caixa aberto (resposta do GET /caixas/{id})
};

// ---------------------------------------------------------------------
// Ajudantes
// ---------------------------------------------------------------------

// atalho para pegar um elemento pelo id
function el(id) {
    return document.getElementById(id);
}

// formata número como dinheiro brasileiro: 1234.5 -> "R$ 1.234,50"
function dinheiro(valor) {
    return Number(valor ?? 0).toLocaleString("pt-BR", { style: "currency", currency: "BRL" });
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

// mostra um aviso no rodapé por alguns segundos
let temporizadorAviso;
function avisar(texto, ehErro = false) {
    const aviso = el("aviso");
    aviso.textContent = texto;
    aviso.classList.toggle("erro", ehErro);
    aviso.hidden = false;
    clearTimeout(temporizadorAviso);
    temporizadorAviso = setTimeout(() => (aviso.hidden = true), ehErro ? 6000 : 3000);
}

// mostra só uma das três telas
function mostrarTela(qual) {
    el("tela-abrir-caixa").hidden = qual !== "abrir";
    el("tela-venda").hidden = qual !== "venda";
    el("tela-resumo").hidden = qual !== "resumo";
    el("btn-fechar-caixa").hidden = qual !== "venda";
}

// ---------------------------------------------------------------------
// Caixa
// ---------------------------------------------------------------------

// atualiza o topo com os dados do caixa aberto
function mostrarCaixa(caixa) {
    estado.caixa = caixa;
    el("info-caixa").textContent =
        `Caixa ${caixa.numero} · ${caixa.operador} · gaveta ${dinheiro(caixa.dinheiroEmGaveta)}`;
    mostrarTela("venda");
}

function semCaixa() {
    estado.caixa = null;
    localStorage.removeItem("caixaId");
    el("info-caixa").textContent = "Nenhum caixa aberto";
    mostrarTela("abrir");
}

// ao abrir a página: se o navegador lembra de um caixa, confere se ele ainda está aberto
async function iniciar() {
    const caixaId = localStorage.getItem("caixaId");
    if (!caixaId) {
        semCaixa();
        return;
    }
    try {
        const caixa = await api("GET", `/caixas/${caixaId}`);
        if (caixa.status === "ABERTO") {
            mostrarCaixa(caixa);
        } else {
            semCaixa();
        }
    } catch (erro) {
        semCaixa();   // caixa sumiu do banco, por exemplo
    }
}

// formulário "Abrir caixa"
el("form-abrir-caixa").addEventListener("submit", async (evento) => {
    evento.preventDefault();   // não deixa o navegador recarregar a página
    const campos = evento.target.elements;
    try {
        const caixa = await api("POST", "/caixas", {
            numero: Number(campos.numero.value),
            operador: campos.operador.value,
            valorAbertura: Number(campos.valorAbertura.value)
        });
        localStorage.setItem("caixaId", caixa.id);   // lembra o caixa mesmo se recarregar a página
        mostrarCaixa(caixa);
        avisar(`Caixa ${caixa.numero} aberto!`);
    } catch (erro) {
        avisar(erro.message, true);
    }
});

// botão "Fechar caixa" no topo: abre a janela de conferência
el("btn-fechar-caixa").addEventListener("click", () => {
    el("form-fechar-caixa").reset();
    el("dialogo-fechar").showModal();
});

el("btn-cancelar-fechamento").addEventListener("click", () => {
    el("dialogo-fechar").close();
});

// confirma o fechamento
el("form-fechar-caixa").addEventListener("submit", async (evento) => {
    evento.preventDefault();
    const valorContado = Number(evento.target.elements.valorContado.value);
    try {
        await api("POST", `/caixas/${estado.caixa.id}/fechar`, { valorContado });
        const resumo = await api("GET", `/caixas/${estado.caixa.id}/resumo`);
        el("dialogo-fechar").close();
        localStorage.removeItem("caixaId");
        mostrarResumo(resumo);
        avisar("Caixa fechado.");
    } catch (erro) {
        el("dialogo-fechar").close();
        avisar(erro.message, true);
    }
});

// monta a tabela do resumo do fechamento
function mostrarResumo(resumo) {
    const formas = {
        DINHEIRO: "Dinheiro",
        CARTAO_DEBITO: "Cartão de débito",
        CARTAO_CREDITO: "Cartão de crédito",
        PIX: "PIX"
    };

    let linhasFormas = "";
    for (const [forma, valor] of Object.entries(resumo.totalPorForma)) {
        linhasFormas += `<tr><td>${formas[forma]}</td><td>${dinheiro(valor)}</td></tr>`;
    }

    // diferença: vermelho se faltou, verde se sobrou
    const diferenca = Number(resumo.diferenca);
    let classe = "";
    let textoDiferenca = "bateu certinho";
    if (diferenca < 0) {
        classe = "falta";
        textoDiferenca = "faltou";
    } else if (diferenca > 0) {
        classe = "sobra";
        textoDiferenca = "sobrou";
    }

    el("conteudo-resumo").innerHTML = `
        <p>Caixa ${resumo.numero} · ${resumo.operador}</p>
        <table class="tabela-resumo">
            <tr class="titulo"><td>Vendas</td><td></td></tr>
            <tr><td>Finalizadas</td><td>${resumo.quantidadeVendas}</td></tr>
            <tr><td>Canceladas</td><td>${resumo.quantidadeCanceladas}</td></tr>
            <tr><td>Total vendido</td><td>${dinheiro(resumo.totalVendido)}</td></tr>
            ${linhasFormas}

            <tr class="titulo"><td>Gaveta (dinheiro)</td><td></td></tr>
            <tr><td>Fundo de troco</td><td>${dinheiro(resumo.valorAbertura)}</td></tr>
            <tr><td>Suprimentos</td><td>${dinheiro(resumo.totalSuprimentos)}</td></tr>
            <tr><td>Sangrias</td><td>− ${dinheiro(resumo.totalSangrias)}</td></tr>
            <tr><td>Esperado</td><td>${dinheiro(resumo.dinheiroEsperado)}</td></tr>
            <tr><td>Contado</td><td>${dinheiro(resumo.valorContado)}</td></tr>
            <tr><td>Diferença (${textoDiferenca})</td><td class="${classe}">${dinheiro(diferenca)}</td></tr>
        </table>`;

    estado.caixa = null;
    el("info-caixa").textContent = "Nenhum caixa aberto";
    mostrarTela("resumo");
}

el("btn-novo-caixa").addEventListener("click", semCaixa);

// ---------------------------------------------------------------------
// Começa aqui
// ---------------------------------------------------------------------
iniciar();
