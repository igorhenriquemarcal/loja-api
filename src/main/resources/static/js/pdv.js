// =====================================================================
// PDV Loja - tela do caixa
// Esta página é o "salão" do restaurante: mostra as coisas ao cliente e
// leva os pedidos ao garçom (a API) usando fetch.
// =====================================================================

// guarda o que a tela precisa lembrar enquanto está aberta
const estado = {
    caixa: null,   // o turno de caixa aberto (resposta do GET /caixas/{id})
    venda: null    // a venda em andamento (resposta do GET /vendas/{id})
};

// nome bonito de cada forma de pagamento (o enum do Java -> texto da tela)
const NOMES_FORMAS = {
    DINHEIRO: "Dinheiro",
    CARTAO_DEBITO: "Cartão de débito",
    CARTAO_CREDITO: "Cartão de crédito",
    PIX: "PIX"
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
    el("acoes-caixa").hidden = qual !== "venda";   // suprimento, sangria e fechar
}

// ---------------------------------------------------------------------
// Caixa
// ---------------------------------------------------------------------

// escreve no topo os dados do caixa aberto
function atualizarTopo(caixa) {
    estado.caixa = caixa;
    el("info-caixa").textContent =
        `Caixa ${caixa.numero} · ${caixa.operador} · gaveta ${dinheiro(caixa.dinheiroEmGaveta)}`;
}

// busca o caixa de novo na API (ex.: depois de uma venda, a gaveta mudou)
async function recarregarCaixa() {
    try {
        atualizarTopo(await api("GET", `/caixas/${estado.caixa.id}`));
    } catch (erro) {
        avisar(erro.message, true);
    }
}

// mostra a tela de venda do caixa aberto
function mostrarCaixa(caixa) {
    atualizarTopo(caixa);
    mostrarTela("venda");
    restaurarVenda();
}

function semCaixa() {
    estado.caixa = null;
    localStorage.removeItem("caixaId");
    localStorage.removeItem("vendaId");
    el("info-caixa").textContent = "Nenhum caixa aberto";
    mostrarTela("abrir");
    carregarCaixasAbertos();
}

// lista os caixas já abertos, com um botão "Retomar" para cada um
async function carregarCaixasAbertos() {
    const area = el("caixas-abertos");
    try {
        const abertos = await api("GET", "/caixas/abertos");
        area.hidden = abertos.length === 0;
        area.innerHTML = "<strong>Caixas já abertos</strong>";
        for (const caixa of abertos) {
            const botao = document.createElement("button");
            botao.className = "botao";
            botao.textContent = `Retomar caixa ${caixa.numero} · ${caixa.operador}`;
            botao.addEventListener("click", () => {
                localStorage.setItem("caixaId", caixa.id);
                mostrarCaixa(caixa);
            });
            area.appendChild(botao);
        }
    } catch (erro) {
        area.hidden = true;
    }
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
        localStorage.removeItem("vendaId");
        mostrarResumo(resumo);
        avisar("Caixa fechado.");
    } catch (erro) {
        el("dialogo-fechar").close();
        avisar(erro.message, true);
    }
});

// monta a tabela do resumo do fechamento
function mostrarResumo(resumo) {
    let linhasFormas = "";
    for (const [forma, valor] of Object.entries(resumo.totalPorForma)) {
        linhasFormas += `<tr><td>${NOMES_FORMAS[forma]}</td><td>${dinheiro(valor)}</td></tr>`;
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
        <p>Caixa ${resumo.numero} · ${escapar(resumo.operador)}</p>
        <table class="tabela-resumo">
            <tr class="titulo"><td>Vendas</td><td></td></tr>
            <tr><td>Finalizadas</td><td>${resumo.quantidadeVendas}</td></tr>
            <tr><td>Canceladas</td><td>${resumo.quantidadeCanceladas}</td></tr>
            <tr><td>Descontos concedidos</td><td>${dinheiro(resumo.totalDescontos)}</td></tr>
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
    estado.venda = null;
    el("info-caixa").textContent = "Nenhum caixa aberto";
    mostrarTela("resumo");
}

el("btn-novo-caixa").addEventListener("click", semCaixa);

// ---------------------------------------------------------------------
// Sangria e suprimento (a mesma janela serve para os dois)
// ---------------------------------------------------------------------

// textos de cada tipo; "caminho" é o final da URL na API
const MOVIMENTACOES = {
    SANGRIA: {
        titulo: "Sangria",
        explicacao: "Tirar dinheiro da gaveta (ex.: levar ao cofre).",
        caminho: "sangrias",
        sucesso: "Sangria registrada."
    },
    SUPRIMENTO: {
        titulo: "Suprimento",
        explicacao: "Pôr dinheiro na gaveta (ex.: mais moedas para troco).",
        caminho: "suprimentos",
        sucesso: "Suprimento registrado."
    }
};

let tipoMovimentacao = null;   // qual dos dois a janela está fazendo agora

function abrirMovimentacao(tipo) {
    tipoMovimentacao = tipo;
    const textos = MOVIMENTACOES[tipo];
    const formulario = el("form-movimentacao");
    formulario.reset();
    el("titulo-movimentacao").textContent = textos.titulo;
    el("explicacao-movimentacao").textContent =
        `${textos.explicacao} Na gaveta agora: ${dinheiro(estado.caixa.dinheiroEmGaveta)}.`;
    el("dialogo-movimentacao").showModal();
    formulario.elements.valor.focus();
}

el("btn-sangria").addEventListener("click", () => abrirMovimentacao("SANGRIA"));
el("btn-suprimento").addEventListener("click", () => abrirMovimentacao("SUPRIMENTO"));
el("btn-cancelar-movimentacao").addEventListener("click", () => el("dialogo-movimentacao").close());

el("form-movimentacao").addEventListener("submit", async (evento) => {
    evento.preventDefault();
    const campos = evento.target.elements;
    const textos = MOVIMENTACOES[tipoMovimentacao];
    try {
        // a API devolve o caixa já atualizado: usamos ele direto no topo
        const caixa = await api("POST", `/caixas/${estado.caixa.id}/${textos.caminho}`, {
            valor: Number(campos.valor.value),
            motivo: campos.motivo.value
        });
        atualizarTopo(caixa);
        el("dialogo-movimentacao").close();
        avisar(`${textos.sucesso} Gaveta: ${dinheiro(caixa.dinheiroEmGaveta)}`);
    } catch (erro) {
        // a janela fica aberta para corrigir o valor (ex.: sangria maior que a gaveta)
        avisar(erro.message, true);
        campos.valor.select();
    }
});

// ---------------------------------------------------------------------
// Venda
// ---------------------------------------------------------------------

// desenha a venda na tela: lista de itens, total, número e pagamento.
// foco: para onde vai o cursor depois ("codigo" = campo de bipar, "pagamento" = campo do valor)
function mostrarVenda(venda, foco = "codigo") {
    estado.venda = venda;
    localStorage.setItem("vendaId", venda.id);

    el("sem-venda").hidden = true;
    el("com-venda").hidden = false;
    el("btn-cancelar-venda").hidden = false;
    el("numero-venda").textContent = `Venda nº ${venda.id}`;
    el("valor-total").textContent = dinheiro(venda.total);

    // subtotal e desconto só aparecem quando existe desconto
    const temDesconto = Number(venda.desconto) > 0;
    el("linhas-desconto").hidden = !temDesconto;
    el("valor-subtotal").textContent = dinheiro(venda.subtotal);
    el("valor-desconto").textContent = "− " + dinheiro(venda.desconto);

    // monta as linhas da tabela criando os elementos um a um
    // (textContent é seguro: o nome do produto nunca vira HTML)
    const corpo = el("lista-itens");
    corpo.innerHTML = "";
    for (const item of venda.itens) {
        const linha = document.createElement("tr");

        const colunas = [
            [item.nomeProduto, ""],
            [item.quantidade, "numero"],
            [dinheiro(item.precoUnitario), "numero"],
            [dinheiro(item.subtotal), "numero"]
        ];
        for (const [texto, classe] of colunas) {
            const celula = document.createElement("td");
            celula.textContent = texto;
            celula.className = classe;
            linha.appendChild(celula);
        }

        // botão de remover o item (×)
        const celulaRemover = document.createElement("td");
        const botao = document.createElement("button");
        botao.className = "botao-remover";
        botao.textContent = "×";
        botao.title = "Remover item";
        botao.addEventListener("click", () => removerItem(item.id));
        celulaRemover.appendChild(botao);
        linha.appendChild(celulaRemover);

        corpo.appendChild(linha);
    }
    el("itens-vazio").hidden = venda.itens.length > 0;

    mostrarPagamento(venda);

    if (foco === "pagamento") {
        el("campo-valor-pagamento").select();
    } else {
        el("campo-codigo").focus();   // o cursor volta para o campo: pronto para o próximo "bip"
    }
}

// parte do pagamento: pago / falta / troco, lista de pagamentos e botão finalizar
function mostrarPagamento(venda) {
    const temItens = venda.itens.length > 0;
    el("area-pagamento").hidden = !temItens;

    const falta = Number(venda.faltaPagar);
    el("valor-pago").textContent = dinheiro(venda.totalPago);
    el("valor-falta").textContent = dinheiro(falta);
    el("valor-falta").className = falta > 0 ? "falta" : "";
    el("valor-troco").textContent = dinheiro(venda.troco);
    el("valor-troco").className = Number(venda.troco) > 0 ? "sobra" : "";

    // já deixa no campo o valor que falta (é o mais comum de digitar)
    el("campo-valor-pagamento").value = falta > 0 ? falta.toFixed(2) : "";

    // lista de pagamentos, cada um com o × para desfazer
    const lista = el("lista-pagamentos");
    lista.innerHTML = "";
    for (const pagamento of venda.pagamentos) {
        const item = document.createElement("li");
        const texto = document.createElement("span");
        texto.textContent = `${NOMES_FORMAS[pagamento.forma]} · ${dinheiro(pagamento.valor)}`;
        const botao = document.createElement("button");
        botao.className = "botao-remover";
        botao.textContent = "×";
        botao.title = "Desfazer pagamento";
        botao.addEventListener("click", () => removerPagamento(pagamento.id));
        item.append(texto, botao);
        lista.appendChild(item);
    }

    // só dá para finalizar quando a venda tem itens e nada falta pagar
    el("btn-finalizar").disabled = !(temItens && falta === 0);

    // desconto só antes do primeiro pagamento (a API também confere isso)
    const jaPagou = venda.pagamentos.length > 0;
    el("btn-desconto").disabled = jaPagou;
    el("btn-desconto").title = jaPagou ? "Remova os pagamentos para dar desconto" : "";
}

function semVenda() {
    estado.venda = null;
    localStorage.removeItem("vendaId");
    el("sem-venda").hidden = false;
    el("com-venda").hidden = true;
    el("btn-cancelar-venda").hidden = true;
    el("area-pagamento").hidden = true;
    el("numero-venda").textContent = "";
    el("linhas-desconto").hidden = true;
    el("valor-total").textContent = dinheiro(0);
}

// depois de recarregar a página: volta para a venda que estava em andamento
async function restaurarVenda() {
    const vendaId = localStorage.getItem("vendaId");
    if (!vendaId) {
        semVenda();
        return;
    }
    try {
        const venda = await api("GET", `/vendas/${vendaId}`);
        if (venda.status === "ABERTA" && venda.caixaId === estado.caixa.id) {
            mostrarVenda(venda);
        } else {
            semVenda();
        }
    } catch (erro) {
        semVenda();
    }
}

async function novaVenda() {
    if (!estado.caixa || estado.venda) {
        return;   // sem caixa aberto, ou já tem venda em andamento
    }
    try {
        const venda = await api("POST", "/vendas", { caixaId: estado.caixa.id });
        mostrarVenda(venda);
    } catch (erro) {
        avisar(erro.message, true);
    }
}

el("btn-nova-venda").addEventListener("click", novaVenda);

// atalho de teclado: F2 abre uma venda nova (como nos PDVs de mercado)
document.addEventListener("keydown", (evento) => {
    if (evento.key === "F2" && !el("tela-venda").hidden) {
        evento.preventDefault();
        novaVenda();
    }
});

// "bipar" um produto: 8 ou 13 números = código de barras; outro número = código interno
el("form-item").addEventListener("submit", async (evento) => {
    evento.preventDefault();
    const campos = evento.target.elements;
    const codigo = campos.codigo.value.trim();
    const quantidade = Number(campos.quantidade.value);

    let corpo;
    if (/^(\d{8}|\d{13})$/.test(codigo)) {
        corpo = { codigoBarras: codigo, quantidade };
    } else if (/^\d+$/.test(codigo)) {
        corpo = { codigoProduto: Number(codigo), quantidade };
    } else {
        avisar("Digite só números: o código de barras ou o código do produto.", true);
        campos.codigo.select();   // o próximo "bip" substitui o texto errado
        return;
    }

    try {
        const venda = await api("POST", `/vendas/${estado.venda.id}/itens`, corpo);
        campos.codigo.value = "";
        campos.quantidade.value = 1;
        mostrarVenda(venda);
    } catch (erro) {
        avisar(erro.message, true);
        campos.codigo.select();   // deixa o código selecionado para corrigir rápido
    }
});

async function removerItem(itemId) {
    try {
        const venda = await api("DELETE", `/vendas/${estado.venda.id}/itens/${itemId}`);
        mostrarVenda(venda);
    } catch (erro) {
        avisar(erro.message, true);
    }
}

el("btn-cancelar-venda").addEventListener("click", async () => {
    if (!confirm(`Cancelar a venda nº ${estado.venda.id}?`)) {
        return;
    }
    try {
        await api("POST", `/vendas/${estado.venda.id}/cancelar`);
        semVenda();
        avisar("Venda cancelada.");
    } catch (erro) {
        avisar(erro.message, true);
    }
});

// ---------------------------------------------------------------------
// Pagamento e finalização
// ---------------------------------------------------------------------

async function pagar(forma) {
    const valor = Number(el("campo-valor-pagamento").value);
    if (!(valor > 0)) {
        avisar("Informe o valor recebido.", true);
        el("campo-valor-pagamento").focus();
        return;
    }
    try {
        const venda = await api("POST", `/vendas/${estado.venda.id}/pagamentos`, { forma, valor });
        mostrarVenda(venda, "pagamento");
    } catch (erro) {
        avisar(erro.message, true);   // ex.: "Só dinheiro gera troco."
        el("campo-valor-pagamento").select();
    }
}

// cada botão de forma usa o data-forma do HTML: <button data-forma="PIX">
for (const botao of document.querySelectorAll("[data-forma]")) {
    botao.addEventListener("click", () => pagar(botao.dataset.forma));
}

// Enter no campo do valor = pagamento em dinheiro (o caso mais comum no balcão)
el("form-pagamento").addEventListener("submit", (evento) => {
    evento.preventDefault();
    pagar("DINHEIRO");
});

async function removerPagamento(pagamentoId) {
    try {
        const venda = await api("DELETE", `/vendas/${estado.venda.id}/pagamentos/${pagamentoId}`);
        mostrarVenda(venda, "pagamento");
    } catch (erro) {
        avisar(erro.message, true);
    }
}

// ---------------------------------------------------------------------
// Desconto
// ---------------------------------------------------------------------

function abrirDesconto() {
    const venda = estado.venda;
    if (!venda || el("area-pagamento").hidden || el("btn-desconto").disabled) {
        return;   // sem itens, ou já começou a pagar
    }
    const formulario = el("form-desconto");
    formulario.reset();
    el("explicacao-desconto").textContent = `Subtotal da venda: ${dinheiro(venda.subtotal)}.`;
    el("dialogo-desconto").showModal();
    formulario.elements.valor.focus();
}

el("btn-desconto").addEventListener("click", abrirDesconto);
el("btn-cancelar-desconto").addEventListener("click", () => el("dialogo-desconto").close());

el("form-desconto").addEventListener("submit", async (evento) => {
    evento.preventDefault();
    const campos = evento.target.elements;

    // monta { valor: 10 } ou { percentual: 10 }: o nome da chave vem do <select>.
    // [campos.tipo.value] entre colchetes = "use o TEXTO desta variável como nome da chave"
    const corpo = { [campos.tipo.value]: Number(campos.valor.value) };

    try {
        const venda = await api("POST", `/vendas/${estado.venda.id}/desconto`, corpo);
        el("dialogo-desconto").close();
        mostrarVenda(venda, "pagamento");
        avisar(`Desconto de ${dinheiro(venda.desconto)} aplicado.`);
    } catch (erro) {
        avisar(erro.message, true);   // ex.: desconto maior que o subtotal
        campos.valor.select();
    }
});

el("btn-remover-desconto").addEventListener("click", async () => {
    try {
        const venda = await api("DELETE", `/vendas/${estado.venda.id}/desconto`);
        mostrarVenda(venda, "pagamento");
        avisar("Desconto removido.");
    } catch (erro) {
        avisar(erro.message, true);
    }
});

// atalho de teclado: F6 abre o desconto
document.addEventListener("keydown", (evento) => {
    if (evento.key === "F6" && !el("tela-venda").hidden) {
        evento.preventDefault();
        abrirDesconto();
    }
});

// ---------------------------------------------------------------------
// Finalização
// ---------------------------------------------------------------------

async function finalizar() {
    if (!estado.venda || el("btn-finalizar").disabled) {
        return;
    }
    try {
        const venda = await api("POST", `/vendas/${estado.venda.id}/finalizar`);

        // mostra o troco bem grande para o operador
        el("troco-total").textContent = dinheiro(venda.total);
        el("troco-pago").textContent = dinheiro(venda.totalPago);
        el("troco-valor").textContent = dinheiro(venda.troco);
        el("dialogo-troco").showModal();
        el("btn-ok-troco").focus();   // Enter fecha a janela

        semVenda();
        recarregarCaixa();   // a gaveta do topo muda se entrou dinheiro
    } catch (erro) {
        avisar(erro.message, true);   // ex.: estoque acabou em outro caixa
    }
}

el("btn-finalizar").addEventListener("click", finalizar);

el("btn-ok-troco").addEventListener("click", () => el("dialogo-troco").close());

// atalho de teclado: F4 finaliza (quando o botão está liberado)
document.addEventListener("keydown", (evento) => {
    if (evento.key === "F4" && !el("tela-venda").hidden) {
        evento.preventDefault();
        finalizar();
    }
});

// ---------------------------------------------------------------------
// Começa aqui
// ---------------------------------------------------------------------
iniciar();
