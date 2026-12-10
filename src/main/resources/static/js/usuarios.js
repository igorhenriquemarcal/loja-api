// =====================================================================
// PDV Loja - usuários (usuarios.html), só para gerentes
// usa os ajudantes do comum.js: el, api, avisar, NOMES_PERFIS, usuarioLogado
// =====================================================================

const telaUsuarios = {
    editando: null,      // null = cadastrando um novo; senão, o usuário que está sendo editado
    redefinindo: null    // o usuário que vai receber senha nova
};

// ---------------------------------------------------------------------
// Lista
// ---------------------------------------------------------------------

async function carregarUsuarios() {
    try {
        mostrarUsuarios(await api("GET", "/usuarios"));
    } catch (erro) {
        avisar(erro.message, true);
    }
}

function mostrarUsuarios(usuarios) {
    const corpo = el("lista-usuarios");
    corpo.innerHTML = "";

    for (const usuario of usuarios) {
        const linha = document.createElement("tr");
        if (!usuario.ativo) {
            linha.className = "linha-inativa";
        }

        for (const texto of [usuario.login, usuario.nome]) {
            const celula = document.createElement("td");
            celula.textContent = texto;   // textContent: nome com "<b>" não vira HTML
            linha.appendChild(celula);
        }

        // etiquetas coloridas de perfil e situação
        const celulaPerfil = document.createElement("td");
        const perfil = document.createElement("span");
        perfil.className = `status etiqueta-perfil-${usuario.perfil}`;
        perfil.textContent = NOMES_PERFIS[usuario.perfil];
        celulaPerfil.appendChild(perfil);
        linha.appendChild(celulaPerfil);

        const celulaSituacao = document.createElement("td");
        const situacao = document.createElement("span");
        situacao.className = "status " + (usuario.ativo ? "status-FINALIZADA" : "status-CANCELADA");
        situacao.textContent = usuario.ativo ? "Ativo" : "Desativado";
        celulaSituacao.appendChild(situacao);
        linha.appendChild(celulaSituacao);

        const celulaAcoes = document.createElement("td");
        celulaAcoes.className = "acoes-linha";
        for (const [rotulo, acao] of [
            ["Editar", () => abrirEdicao(usuario)],
            ["Senha", () => abrirRedefinicao(usuario)]
        ]) {
            const botao = document.createElement("button");
            botao.className = "botao botao-pequeno";
            botao.textContent = rotulo;
            botao.addEventListener("click", acao);
            celulaAcoes.appendChild(botao);
        }
        linha.appendChild(celulaAcoes);

        corpo.appendChild(linha);
    }
}

// ---------------------------------------------------------------------
// Novo / editar (a mesma janela)
// ---------------------------------------------------------------------

function prepararJanelaUsuario(cadastrando) {
    // mostra os campos de cadastro (login, senha) OU o de edição (ativo)
    for (const campo of document.querySelectorAll(".so-no-cadastro")) {
        campo.hidden = !cadastrando;
    }
    for (const campo of document.querySelectorAll(".so-na-edicao")) {
        campo.hidden = cadastrando;
    }
    const campos = el("form-usuario").elements;
    campos.login.required = cadastrando;
    campos.senha.required = cadastrando;
}

el("btn-novo-usuario").addEventListener("click", () => {
    telaUsuarios.editando = null;
    el("form-usuario").reset();
    el("titulo-usuario").textContent = "Novo usuário";
    prepararJanelaUsuario(true);
    el("dialogo-usuario").showModal();
    el("form-usuario").elements.login.focus();
});

function abrirEdicao(usuario) {
    telaUsuarios.editando = usuario;
    const campos = el("form-usuario").elements;
    el("form-usuario").reset();
    el("titulo-usuario").textContent = `Editar · ${usuario.login}`;
    campos.nome.value = usuario.nome;
    campos.perfil.value = usuario.perfil;
    campos.ativo.checked = usuario.ativo;
    prepararJanelaUsuario(false);
    el("dialogo-usuario").showModal();
    campos.nome.focus();
}

el("btn-cancelar-usuario").addEventListener("click", () => el("dialogo-usuario").close());

el("form-usuario").addEventListener("submit", async (evento) => {
    evento.preventDefault();
    const campos = evento.target.elements;

    try {
        if (telaUsuarios.editando === null) {
            const novo = await api("POST", "/usuarios", {
                login: campos.login.value.trim(),
                nome: campos.nome.value,
                senha: campos.senha.value,
                perfil: campos.perfil.value
            });
            avisar(`Usuário ${novo.login} cadastrado. Entregue a senha inicial pessoalmente.`);
        } else {
            await api("PUT", `/usuarios/${telaUsuarios.editando.id}`, {
                nome: campos.nome.value,
                perfil: campos.perfil.value,
                ativo: campos.ativo.checked
            });
            avisar("Usuário atualizado.");
        }
        el("dialogo-usuario").close();
        carregarUsuarios();
    } catch (erro) {
        // ex.: "Já existe um usuário com o login ana." ou "A loja precisa de pelo menos um gerente ativo."
        avisar(erro.message, true);
    }
});

// ---------------------------------------------------------------------
// Redefinir senha de outra pessoa
// ---------------------------------------------------------------------

function abrirRedefinicao(usuario) {
    telaUsuarios.redefinindo = usuario;
    el("form-redefinir").reset();
    el("explicacao-redefinir").textContent =
        `Nova senha para ${usuario.nome} (${usuario.login}). Entregue pessoalmente e peça para trocar em "Minha senha".`;
    el("dialogo-redefinir").showModal();
    el("form-redefinir").elements.novaSenha.focus();
}

el("btn-cancelar-redefinir").addEventListener("click", () => el("dialogo-redefinir").close());

el("form-redefinir").addEventListener("submit", async (evento) => {
    evento.preventDefault();
    const campos = evento.target.elements;

    // conferir a repetição é só para ajudar quem digita; a regra de tamanho a API confere de novo
    if (campos.novaSenha.value !== campos.confirmacao.value) {
        avisar("As duas senhas não são iguais.", true);
        campos.confirmacao.select();
        return;
    }
    try {
        await api("POST", `/usuarios/${telaUsuarios.redefinindo.id}/senha`, { novaSenha: campos.novaSenha.value });
        el("dialogo-redefinir").close();
        avisar(`Senha de ${telaUsuarios.redefinindo.login} redefinida.`);
    } catch (erro) {
        avisar(erro.message, true);
    }
});

// ---------------------------------------------------------------------
// Começa aqui
// ---------------------------------------------------------------------
carregarUsuarios();
