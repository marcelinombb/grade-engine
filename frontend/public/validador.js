/**
 * Validador de fórmulas de cálculo de notas, em JavaScript puro.
 *
 * Reimplementação fiel da gramática do motor Java (com.gradeengine.domain
 * Lexer + Parser): mesmos tokens, mesma precedência, mesmas mensagens de
 * erro e o mesmo limite de profundidade de aninhamento (200 níveis).
 * Não avalia a fórmula (não precisa de contexto de notas) -- só confirma
 * que ela é sintaticamente válida, para dar feedback imediato no momento
 * de cadastro, antes de enviar ao backend.
 *
 * Gramática:
 *   comparacao := expressao (('>' | '<' | '>=' | '<=' | '=' | '!') expressao)?
 *   expressao  := termo (('+' | '-') termo)*
 *   termo      := fator (('*' | '/') fator)*
 *   fator      := NUMBER | IDENT | IDENT '(' (comparacao (',' comparacao)*)? ')' | '(' comparacao ')'
 *
 * Uso:
 *   const resultado = validarFormula("media(P1, P2)");
 *   resultado.valida       // true | false
 *   resultado.descricao    // string, só quando valida === true
 *   resultado.erro         // string, só quando valida === false
 */
(function (root, factory) {
    if (typeof module === "object" && module.exports) {
        module.exports = factory();
    } else {
        const api = factory();
        root.validarFormula = api.validarFormula;
        root.avaliarFormula = api.avaliarFormula;
        root.calcularNotaNecessaria = api.calcularNotaNecessaria;
    }
})(typeof self !== "undefined" ? self : this, function () {
    "use strict";

    const PROFUNDIDADE_MAXIMA = 200;

    class ErroDeFormula extends Error {
        constructor(mensagem) {
            super(mensagem);
        }
    }

    // ---------------------------------------------------------------
    // Lexer
    // ---------------------------------------------------------------

    const TIPO = Object.freeze({
        NUMBER: "NUMBER",
        STRING: "STRING",
        IDENT: "IDENT",
        PLUS: "PLUS",
        MINUS: "MINUS",
        STAR: "STAR",
        SLASH: "SLASH",
        LEFT_PAREN: "LEFT_PAREN",
        RIGHT_PAREN: "RIGHT_PAREN",
        COMMA: "COMMA",
        GREATER: "GREATER",
        LESS: "LESS",
        GREATER_EQ: "GREATER_EQ",
        LESS_EQ: "LESS_EQ",
        EQUAL: "EQUAL",
        NOT_EQUAL: "NOT_EQUAL",
        AND: "AND",
        OR: "OR",
        NAO: "NAO",
        DEFINIR: "DEFINIR",
        ENTAO: "ENTAO",
        SENAO: "SENAO",
        CASO: "CASO",
        QUANDO: "QUANDO",
        FIM: "FIM",
        RETORNAR: "RETORNAR",
    });

    function token(tipo, valor) {
        return { tipo, valor };
    }

    function isDigit(ch) {
        return ch >= "0" && ch <= "9";
    }

    // Equivalente a Character.isLetterOrDigit para o alfabeto usado nas
    // fórmulas: letras ASCII/unicode básicas, dígitos e '_'.
    function isLetterOrDigit(ch) {
        return /[\p{L}\p{N}_]/u.test(ch);
    }

    function isComparacao(ch) {
        return ch === "<" || ch === ">" || ch === "=" || ch === "!";
    }

    class Lexer {
        constructor(input) {
            this.input = input;
            this.cursor = 0;
        }

        peek() {
            if (this.cursor >= this.input.length) return null;
            return this.input[this.cursor];
        }

        advance() {
            const ch = this.peek();
            this.cursor += 1;
            return ch;
        }

        tokens() {
            const resultado = [];
            let tok;
            while ((tok = this.nextToken()) !== null) {
                resultado.push(tok);
            }
            return resultado;
        }

        nextToken() {
            for (;;) {
                const ch = this.advance();
                if (ch === null) return null;

                switch (ch) {
                    case " ":
                    case "\n":
                    case "\t":
                    case "\r":
                    case ";":
                        continue;
                    case "+":
                        return token(TIPO.PLUS);
                    case "-":
                        return token(TIPO.MINUS);
                    case "*":
                        return token(TIPO.STAR);
                    case "/":
                        if (this.peek() === "/") {
                            this.advance();
                            while (this.peek() !== null && this.peek() !== "\n") {
                                this.advance();
                            }
                            continue;
                        }
                        return token(TIPO.SLASH);
                    case "(":
                        return token(TIPO.LEFT_PAREN);
                    case ")":
                        return token(TIPO.RIGHT_PAREN);
                    case ",":
                        return token(TIPO.COMMA);
                    case "|":
                        if (this.peek() === "|") this.advance();
                        return token(TIPO.OR);
                    case "&":
                        if (this.peek() === "&") this.advance();
                        return token(TIPO.AND);
                    case '"':
                        return this.consumeStringChars();
                    default:
                        if (isComparacao(ch)) return this.consumeComparationChars(ch);
                        if (isDigit(ch)) return this.consumeNumberChars(ch);
                        if (isLetterOrDigit(ch)) return this.consumeIdentifierChars(ch);
                        throw new ErroDeFormula(`Caractere inválido na fórmula: '${ch}'`);
                }
            }
        }

        consumeNumberChars(chInicial) {
            let numero = chInicial;
            let hasDot = false;

            for (;;) {
                const peeked = this.peek();
                if (peeked === null) break;

                if (isDigit(peeked) || peeked === ".") {
                    if (peeked === "." && hasDot) {
                        throw new ErroDeFormula(`Numero inválido ${numero}${peeked}`);
                    } else if (peeked === ".") {
                        hasDot = true;
                    }
                    numero += this.advance();
                } else {
                    break;
                }
            }

            let valor = Number(numero);
            if (Number.isNaN(valor)) {
                throw new ErroDeFormula(`Número inválido na fórmula: ${numero}`);
            }
            let porcentagem = false;
            if (this.peek() === "%") {
                this.advance();
                valor = valor / 100;
                porcentagem = true;
            }
            return porcentagem ? { tipo: TIPO.NUMBER, valor, porcentagem: true } : token(TIPO.NUMBER, valor);
        }

        consumeIdentifierChars(chInicial) {
            let identifier = chInicial;

            for (;;) {
                const peeked = this.peek();
                if (peeked === null) break;

                if (isLetterOrDigit(peeked)) {
                    identifier += this.advance();
                } else {
                    break;
                }
            }

            const norm = identifier.toLowerCase();
            if (norm === "e" || norm === "and") return token(TIPO.AND);
            if (norm === "ou" || norm === "or") return token(TIPO.OR);
            if (norm === "nao" || norm === "não" || norm === "not") return token(TIPO.NAO);
            if (norm === "definir") return token(TIPO.DEFINIR);
            if (norm === "entao" || norm === "então") return token(TIPO.ENTAO);
            if (norm === "senao" || norm === "senão") return token(TIPO.SENAO);
            if (norm === "caso") return token(TIPO.CASO);
            if (norm === "quando") return token(TIPO.QUANDO);
            if (norm === "fim" || norm === "fim_se" || norm === "fim_caso") return token(TIPO.FIM);
            if (norm === "retornar") return token(TIPO.RETORNAR);
            return token(TIPO.IDENT, identifier);
        }

        consumeComparationChars(ch) {
            switch (ch) {
                case "=":
                    if (this.peek() === "=") this.advance();
                    return token(TIPO.EQUAL);
                case "<":
                    if (this.peek() === "=") {
                        this.advance();
                        return token(TIPO.LESS_EQ);
                    }
                    return token(TIPO.LESS);
                case ">":
                    if (this.peek() === "=") {
                        this.advance();
                        return token(TIPO.GREATER_EQ);
                    }
                    return token(TIPO.GREATER);
                case "!":
                    if (this.peek() === "=") this.advance();
                    return token(TIPO.NOT_EQUAL);
                default:
                    throw new ErroDeFormula(`caractere inválido: ${ch}`);
            }
        }

        consumeStringChars() {
            let texto = "";
            for (;;) {
                const ch = this.advance();
                if (ch === null || ch === "\n" || ch === "\r") {
                    throw new ErroDeFormula("Literal textual não fechado na fórmula");
                }
                if (ch === '"') {
                    return token(TIPO.STRING, texto);
                }
                if (ch === "\\") {
                    const prox = this.advance();
                    if (prox === null) {
                        throw new ErroDeFormula("Literal textual não fechado na fórmula");
                    }
                    if (prox === '"' || prox === "\\") {
                        texto += prox;
                    } else {
                        throw new ErroDeFormula(`Caractere inválido na fórmula: '\\${prox}'`);
                    }
                } else {
                    texto += ch;
                }
            }
        }
    }

    // ---------------------------------------------------------------
    // Parser (recursivo descendente) -- produz uma AST mínima, só o
    // suficiente para validar a gramática e descrever o resultado.
    // ---------------------------------------------------------------

    function expr(tipo, props) {
        return Object.assign({ tipo }, props);
    }

    const COMPARACOES = new Set(["Maior", "Menor", "MaiorIgual", "MenorIgual", "Igual", "Diferente"]);

    function isCondicaoValida(node) {
        if (!node) return false;
        if (COMPARACOES.has(node.tipo)) return true;
        if (node.tipo === "LogicoE" || node.tipo === "LogicoOu") {
            return isCondicaoValida(node.esquerda) && isCondicaoValida(node.direita);
        }
        if (node.tipo === "LogicoNao") {
            return isCondicaoValida(node.expr);
        }
        return false;
    }

    class Parser {
        constructor(tokens) {
            this.tokens = tokens;
            this.cursor = 0;
            this.profundidadeAtual = 0;
        }

        peek() {
            if (this.cursor >= this.tokens.length) return null;
            return this.tokens[this.cursor];
        }

        advance() {
            const tok = this.peek();
            this.cursor += 1;
            return tok;
        }

        aindaFaltamTokens() {
            return this.cursor < this.tokens.length;
        }

        parse() {
            const resultado = this.bloco();
            if (this.aindaFaltamTokens()) {
                throw new ErroDeFormula("Expressão inválida na fórmula");
            }
            return resultado;
        }

        bloco() {
            const declaracoes = [];
            while (this.peek() && this.peek().tipo === TIPO.DEFINIR) {
                this.advance(); // consome DEFINIR
                const idTok = this.peek();
                if (!idTok || idTok.tipo !== TIPO.IDENT) {
                    throw new ErroDeFormula("Esperado nome de variável após DEFINIR");
                }
                const nomeVar = idTok.valor;
                this.advance();

                const igualTok = this.peek();
                if (!igualTok || igualTok.tipo !== TIPO.EQUAL) {
                    throw new ErroDeFormula(`Esperado '=' após 'DEFINIR ${nomeVar}'`);
                }
                this.advance(); // consome '='

                const valor = this.logicaOu();
                declaracoes.push({ nome: nomeVar, valor });
            }

            if (this.peek() && this.peek().tipo === TIPO.RETORNAR) {
                this.advance(); // consome RETORNAR opcional
                const apos = this.peek();
                if (!apos || apos.tipo === TIPO.SENAO || apos.tipo === TIPO.QUANDO || apos.tipo === TIPO.FIM) {
                    throw new ErroDeFormula("Esperada expressão após RETORNAR");
                }
            }

            const resultado = this.logicaOu();
            if (declaracoes.length === 0) {
                return resultado;
            }
            return expr("Bloco", { declaracoes, resultado });
        }

        parseBlocoSe(consumirFim) {
            const condicao = this.logicaOu();
            if (!isCondicaoValida(condicao)) {
                throw new ErroDeFormula("A condição após SE deve ser uma comparação");
            }

            const entaoTok = this.peek();
            if (!entaoTok || entaoTok.tipo !== TIPO.ENTAO) {
                throw new ErroDeFormula("Esperado ENTAO após a condição do SE");
            }
            this.advance(); // consome ENTAO

            const ramoVerdadeiro = this.bloco();

            const senaoTok = this.peek();
            if (!senaoTok || senaoTok.tipo !== TIPO.SENAO) {
                throw new ErroDeFormula("Esperado SENAO no bloco SE ... ENTAO");
            }
            this.advance(); // consome SENAO

            let ramoFalso;
            const prox = this.peek();
            const proxDepois = this.cursor + 1 < this.tokens.length ? this.tokens[this.cursor + 1] : null;
            if (prox && prox.tipo === TIPO.IDENT
                && (prox.valor.toLowerCase() === "se" || prox.valor.toLowerCase() === "if")
                && !(proxDepois && proxDepois.tipo === TIPO.LEFT_PAREN)) {
                this.advance(); // consome SE de SENAO SE
                ramoFalso = this.parseBlocoSe(false);
            } else {
                ramoFalso = this.bloco();
            }

            if (consumirFim && this.peek() && this.peek().tipo === TIPO.FIM) {
                this.advance(); // consome FIM opcional
            }

            return expr("Funcao", { nome: "se", args: [condicao, ramoVerdadeiro, ramoFalso] });
        }

        parseBlocoCaso() {
            const ramos = [];
            while (this.peek() && this.peek().tipo === TIPO.QUANDO) {
                this.advance(); // consome QUANDO
                const condicao = this.logicaOu();
                if (!isCondicaoValida(condicao)) {
                    throw new ErroDeFormula("A condição após QUANDO deve ser uma comparação");
                }

                const entaoTok = this.peek();
                if (!entaoTok || entaoTok.tipo !== TIPO.ENTAO) {
                    throw new ErroDeFormula("Esperado ENTAO após a condição do QUANDO");
                }
                this.advance(); // consome ENTAO

                const resultado = this.bloco();
                ramos.push({ condicao, resultado });
            }

            if (ramos.length === 0) {
                throw new ErroDeFormula("Esperado ao menos um ramo QUANDO após CASO");
            }

            const senaoTok = this.peek();
            if (!senaoTok || senaoTok.tipo !== TIPO.SENAO) {
                throw new ErroDeFormula("Esperado SENAO no bloco CASO ... QUANDO");
            }
            this.advance(); // consome SENAO

            const senao = this.bloco();

            if (this.peek() && this.peek().tipo === TIPO.FIM) {
                this.advance(); // consome FIM opcional
            }

            return expr("Caso", { ramos, senao });
        }

        fator() {
            this.profundidadeAtual += 1;
            if (this.profundidadeAtual > PROFUNDIDADE_MAXIMA) {
                throw new ErroDeFormula(
                    `Fórmula excede a profundidade máxima permitida (${PROFUNDIDADE_MAXIMA} níveis de aninhamento)`
                );
            }
            try {
                return this.fatorSemLimite();
            } finally {
                this.profundidadeAtual -= 1;
            }
        }

        fatorSemLimite() {
            const atual = this.peek();

            if (atual && atual.tipo === TIPO.NUMBER) {
                this.advance();
                return expr("Numero", atual.porcentagem ? { valor: atual.valor, porcentagem: true } : { valor: atual.valor });
            }

            if (atual && atual.tipo === TIPO.STRING) {
                this.advance();
                return expr("Texto", { valor: atual.valor });
            }

            if (atual && atual.tipo === TIPO.CASO) {
                this.advance();
                return this.parseBlocoCaso();
            }

            if (atual && atual.tipo === TIPO.IDENT) {
                this.advance();
                const nome = atual.valor;
                const nomeNormalizado = nome.toLowerCase();
                const proximo = this.peek();

                if (proximo && proximo.tipo === TIPO.LEFT_PAREN) {
                    if (nomeNormalizado === "if" || nomeNormalizado === "se") return this.parseIf(nome);
                    if (nomeNormalizado === "media") return this.parseMedia(nome);
                    if (nomeNormalizado === "min" || nomeNormalizado === "minimo" || nomeNormalizado === "mínimo" || nomeNormalizado === "menor"
                        || nomeNormalizado === "max" || nomeNormalizado === "maximo" || nomeNormalizado === "máximo" || nomeNormalizado === "maior") return this.parseMinMax(nome);
                    if (nomeNormalizado === "se_vazio") return this.parseSeVazio(nome);
                    if (nomeNormalizado === "round" || nomeNormalizado === "arred") return this.parseRound(nome);
                    if (nomeNormalizado === "soma" || nomeNormalizado === "sum") return this.parseChamadaComAridadeMinima(nome, 1);
                    if (nomeNormalizado === "limitar" || nomeNormalizado === "clamp") return this.parseLimitar(nome);
                    if (nomeNormalizado === "media_maiores") return this.parseChamadaComAridadeMinima(nome, 2);
                    if (nomeNormalizado === "media_ponderada") return this.parseMediaPonderada(nome);
                    throw new ErroDeFormula(`A função '${nome}' não existe`);
                }

                if (nomeNormalizado === "se" || nomeNormalizado === "if") {
                    return this.parseBlocoSe(true);
                }

                return expr("Variavel", { nome });
            }

            if (atual && atual.tipo === TIPO.LEFT_PAREN) {
                this.advance();
                const interno = this.logicaOu();
                const fechamento = this.peek();
                if (fechamento && fechamento.tipo === TIPO.RIGHT_PAREN) {
                    this.advance();
                    return interno;
                }
                throw new ErroDeFormula("Parêntese não fechado na fórmula");
            }

            throw new ErroDeFormula("Expressão inválida na fórmula");
        }

        expressao() {
            let esquerda = this.termo();

            for (;;) {
                const atual = this.peek();
                if (atual && atual.tipo === TIPO.PLUS) {
                    this.advance();
                    esquerda = expr("Soma", { esquerda, direita: this.termo() });
                } else if (atual && atual.tipo === TIPO.MINUS) {
                    this.advance();
                    esquerda = expr("Subtracao", { esquerda, direita: this.termo() });
                } else {
                    break;
                }
            }

            return esquerda;
        }

        logicaOu() {
            let esquerda = this.logicaE();

            for (;;) {
                const atual = this.peek();
                if (atual && atual.tipo === TIPO.OR) {
                    this.advance();
                    esquerda = expr("LogicoOu", { esquerda, direita: this.logicaE() });
                } else {
                    break;
                }
            }

            return esquerda;
        }

        logicaE() {
            let esquerda = this.logicaNao();

            for (;;) {
                const atual = this.peek();
                if (atual && atual.tipo === TIPO.AND) {
                    this.advance();
                    esquerda = expr("LogicoE", { esquerda, direita: this.logicaNao() });
                } else {
                    break;
                }
            }

            return esquerda;
        }

        logicaNao() {
            const atual = this.peek();
            if (atual && atual.tipo === TIPO.NAO) {
                this.advance();
                return expr("LogicoNao", { expr: this.logicaNao() });
            }
            return this.comparacao();
        }

        comparacao() {
            const esquerda = this.expressao();
            const atual = this.peek();

            if (atual === null) return esquerda;

            switch (atual.tipo) {
                case TIPO.GREATER:
                    this.advance();
                    return expr("Maior", { esquerda, direita: this.expressao() });
                case TIPO.LESS:
                    this.advance();
                    return expr("Menor", { esquerda, direita: this.expressao() });
                case TIPO.GREATER_EQ:
                    this.advance();
                    return expr("MaiorIgual", { esquerda, direita: this.expressao() });
                case TIPO.LESS_EQ:
                    this.advance();
                    return expr("MenorIgual", { esquerda, direita: this.expressao() });
                case TIPO.EQUAL:
                    this.advance();
                    return expr("Igual", { esquerda, direita: this.expressao() });
                case TIPO.NOT_EQUAL:
                    this.advance();
                    return expr("Diferente", { esquerda, direita: this.expressao() });
                default:
                    return esquerda;
            }
        }

        termo() {
            let esquerda = this.fator();

            for (;;) {
                const atual = this.peek();
                if (atual && atual.tipo === TIPO.STAR) {
                    this.advance();
                    esquerda = expr("Multiplicacao", { esquerda, direita: this.fator() });
                } else if (atual && atual.tipo === TIPO.SLASH) {
                    this.advance();
                    esquerda = expr("Divisao", { esquerda, direita: this.fator() });
                } else {
                    break;
                }
            }

            return esquerda;
        }

        consumeFunction(nome) {
            const args = [];

            this.advance(); // consome o '(' -- fator() só espiou, não consumiu

            const atual = this.peek();
            if (atual && atual.tipo === TIPO.RIGHT_PAREN) {
                this.advance();
                return expr("Funcao", { nome, args });
            }

            for (;;) {
                args.push(this.logicaOu());

                const separador = this.peek();
                if (separador && separador.tipo === TIPO.COMMA) {
                    this.advance();
                    continue;
                }
                if (separador && separador.tipo === TIPO.RIGHT_PAREN) {
                    this.advance();
                    break;
                }
                throw new ErroDeFormula("Parêntese não fechado na fórmula");
            }

            return expr("Funcao", { nome, args });
        }

        parseChamadaComAridadeMinima(nome, minimo) {
            const chamada = this.consumeFunction(nome);

            if (chamada.args.length < minimo) {
                throw new ErroDeFormula(
                    `${chamada.args.length} argumentos encontrados, onde no mínimo ${minimo} ` +
                        `eram esperados para ${nome}(...).`
                );
            }

            return chamada;
        }

        parseIf(nome) {
            const chamada = this.parseChamadaComAridadeMinima(nome, 3);
            if (!isCondicaoValida(chamada.args[0])) {
                throw new ErroDeFormula("O primeiro argumento deve ser uma comparação");
            }
            return chamada;
        }

        parseLimitar(nome) {
            return this.parseAridadeExata(nome, 3);
        }

        parseAridadeExata(nome, exato) {
            const chamada = this.parseChamadaComAridadeMinima(nome, exato);
            if (chamada.args.length > exato) {
                throw new ErroDeFormula(
                    `${chamada.args.length} argumentos encontrados, mas exatamente ${exato} eram esperados para ${nome}(...).`
                );
            }
            return chamada;
        }

        parseMediaPonderada(nome) {
            const chamada = this.parseChamadaComAridadeMinima(nome, 2);
            if (chamada.args.length % 2 !== 0) {
                throw new ErroDeFormula(
                    `MEDIA_PONDERADA exige pares (nota, peso), mas recebeu ${chamada.args.length} argumento(s).`
                );
            }
            return chamada;
        }

        parseMedia(nome) {
            return this.parseChamadaComAridadeMinima(nome, 1);
        }

        parseMinMax(nome) {
            return this.parseChamadaComAridadeMinima(nome, 1);
        }

        parseSeVazio(nome) {
            const chamada = this.parseChamadaComAridadeMinima(nome, 2);
            if (chamada.args.length > 2) {
                throw new ErroDeFormula(
                    `${chamada.args.length} argumentos encontrados, mas exatamente 2 eram esperados para ${nome}(...).`
                );
            }
            return chamada;
        }

        parseRound(nome) {
            const chamada = this.parseChamadaComAridadeMinima(nome, 1);
            if (chamada.args.length > 2) {
                throw new ErroDeFormula(
                    `${chamada.args.length} argumentos encontrados, mas no máximo 2 eram esperados para ${nome}(...).`
                );
            }
            return chamada;
        }
    }

    // ---------------------------------------------------------------
    // Descrição legível da AST (equivalente a Expr.descrever no Java)
    // ---------------------------------------------------------------

    const OPERADORES = {
        Soma: "+",
        Subtracao: "-",
        Multiplicacao: "*",
        Divisao: "/",
        Maior: ">",
        Menor: "<",
        MaiorIgual: ">=",
        MenorIgual: "<=",
        Igual: "==",
        Diferente: "!=",
        LogicoE: "E",
        LogicoOu: "OU",
    };

    function escaparTexto(valor) {
        return String(valor).replace(/\\/g, "\\\\").replace(/"/g, '\\"');
    }

    function descrever(node) {
        switch (node.tipo) {
            case "Numero":
                return `Número: ${node.valor}`;
            case "Texto":
                return `Texto: "${escaparTexto(node.valor)}"`;
            case "Variavel":
                return `Variável: ${node.nome}`;
            case "Bloco": {
                const decls = node.declaracoes.map(a => `DEFINIR ${a.nome} = ${descrever(a.valor)}`).join("; ");
                return `${decls}; ${descrever(node.resultado)}`;
            }
            case "Caso": {
                const quandoStr = node.ramos
                    .map(q => `QUANDO ${descrever(q.condicao)} ENTAO ${descrever(q.resultado)}`)
                    .join(" ");
                return `CASO ${quandoStr} SENAO ${descrever(node.senao)} FIM`;
            }
            case "LogicoNao":
                return `NAO (${descrever(node.expr)})`;
            case "Funcao": {
                const args = node.args.map(descrever);
                const nomeFn = node.nome.toLowerCase();
                if (nomeFn === "if" || nomeFn === "se") {
                    return `${node.nome}(${args[0]}, ${args[1]}, ${args[2]})`;
                }
                return `${node.nome}(${args.join(", ")})`;
            }
            default:
                return `${descrever(node.esquerda)} ${OPERADORES[node.tipo]} ${descrever(node.direita)}`;
        }
    }

    function coletarVariaveis(node, acumulador, locais = new Set()) {
        if (!node) return;
        switch (node.tipo) {
            case "Numero":
            case "Texto":
                break;
            case "Variavel":
                if (!locais.has(node.nome.toLowerCase())) {
                    acumulador.add(node.nome);
                }
                break;
            case "Bloco": {
                const locaisBloco = new Set(locais);
                for (const attr of node.declaracoes) {
                    coletarVariaveis(attr.valor, acumulador, locaisBloco);
                    locaisBloco.add(attr.nome.toLowerCase());
                }
                coletarVariaveis(node.resultado, acumulador, locaisBloco);
                break;
            }
            case "Caso": {
                for (const ramo of node.ramos) {
                    coletarVariaveis(ramo.condicao, acumulador, locais);
                    coletarVariaveis(ramo.resultado, acumulador, locais);
                }
                coletarVariaveis(node.senao, acumulador, locais);
                break;
            }
            case "LogicoNao":
                coletarVariaveis(node.expr, acumulador, locais);
                break;
            case "Funcao":
                node.args.forEach(arg => coletarVariaveis(arg, acumulador, locais));
                break;
            default:
                if (node.esquerda) coletarVariaveis(node.esquerda, acumulador, locais);
                if (node.direita) coletarVariaveis(node.direita, acumulador, locais);
                break;
        }
    }

    function inferirTipo(node) {
        if (!node) return "NUMERIC";
        switch (node.tipo) {
            case "Numero":
            case "Variavel":
                return "NUMERIC";
            case "Texto":
                return "TEXT";
            case "Soma":
            case "Subtracao":
            case "Multiplicacao":
            case "Divisao":
                if (inferirTipo(node.esquerda) !== "NUMERIC" || inferirTipo(node.direita) !== "NUMERIC") {
                    throw new ErroDeFormula("Operação aritmética exige valores numéricos");
                }
                return "NUMERIC";
            case "Maior":
            case "Menor":
            case "MaiorIgual":
            case "MenorIgual":
            case "Igual":
            case "Diferente":
                if (inferirTipo(node.esquerda) !== "NUMERIC" || inferirTipo(node.direita) !== "NUMERIC") {
                    throw new ErroDeFormula("Comparação exige valores numéricos");
                }
                return "NUMERIC";
            case "LogicoE":
            case "LogicoOu":
                if (inferirTipo(node.esquerda) !== "NUMERIC" || inferirTipo(node.direita) !== "NUMERIC") {
                    throw new ErroDeFormula("Operação lógica exige expressão numérica ou de comparação");
                }
                return "NUMERIC";
            case "LogicoNao":
                if (inferirTipo(node.expr) !== "NUMERIC") {
                    throw new ErroDeFormula("Operação lógica exige expressão numérica ou de comparação");
                }
                return "NUMERIC";
            case "Bloco": {
                for (const attr of node.declaracoes) {
                    if (inferirTipo(attr.valor) !== "NUMERIC") {
                        throw new ErroDeFormula(`Declaração 'DEFINIR ${attr.nome}' exige valor numérico`);
                    }
                }
                return inferirTipo(node.resultado);
            }
            case "Caso": {
                let tipoEsperado = null;
                for (const ramo of node.ramos) {
                    if (inferirTipo(ramo.condicao) !== "NUMERIC") {
                        throw new ErroDeFormula("Comparação exige valores numéricos");
                    }
                    const tipoRamo = inferirTipo(ramo.resultado);
                    if (tipoEsperado === null) {
                        tipoEsperado = tipoRamo;
                    } else if (tipoRamo !== tipoEsperado) {
                        throw new ErroDeFormula(
                            "Os ramos de CASO devem retornar o mesmo tipo (não é permitido misturar texto e número)"
                        );
                    }
                }
                const tipoSenao = inferirTipo(node.senao);
                if (tipoEsperado !== null && tipoSenao !== tipoEsperado) {
                    throw new ErroDeFormula(
                        "Os ramos de CASO devem retornar o mesmo tipo (não é permitido misturar texto e número)"
                    );
                }
                return tipoSenao;
            }
            case "Funcao": {
                const fn = node.nome.toLowerCase();
                if (fn === "se" || fn === "if") {
                    if (inferirTipo(node.args[0]) !== "NUMERIC") {
                        throw new ErroDeFormula("Comparação exige valores numéricos");
                    }
                    const ramoV = inferirTipo(node.args[1]);
                    const ramoF = inferirTipo(node.args[2]);
                    if (ramoV !== ramoF) {
                        throw new ErroDeFormula(
                            "Os ramos de SE devem retornar o mesmo tipo (não é permitido misturar texto e número)"
                        );
                    }
                    return ramoV;
                }
                for (const arg of node.args) {
                    if (inferirTipo(arg) !== "NUMERIC") {
                        throw new ErroDeFormula(`A função '${node.nome}' exige argumentos numéricos`);
                    }
                }
                return "NUMERIC";
            }
            default:
                return "NUMERIC";
        }
    }

    function coletarLiteraisTexto(node, acumulador = new Set()) {
        if (!node) return Array.from(acumulador);
        switch (node.tipo) {
            case "Texto":
                acumulador.add(node.valor);
                break;
            case "Bloco":
                for (const attr of node.declaracoes) {
                    coletarLiteraisTexto(attr.valor, acumulador);
                }
                coletarLiteraisTexto(node.resultado, acumulador);
                break;
            case "Caso":
                for (const ramo of node.ramos) {
                    coletarLiteraisTexto(ramo.condicao, acumulador);
                    coletarLiteraisTexto(ramo.resultado, acumulador);
                }
                coletarLiteraisTexto(node.senao, acumulador);
                break;
            case "LogicoNao":
                coletarLiteraisTexto(node.expr, acumulador);
                break;
            case "Funcao":
                node.args.forEach(arg => coletarLiteraisTexto(arg, acumulador));
                break;
            default:
                if (node.esquerda) coletarLiteraisTexto(node.esquerda, acumulador);
                if (node.direita) coletarLiteraisTexto(node.direita, acumulador);
                break;
        }
        return Array.from(acumulador);
    }

    // ---------------------------------------------------------------
    // Avaliador determinístico client-side (para modo offline / GitHub Pages)
    // ---------------------------------------------------------------

    function arredondar(valor, precisao, modo) {
        const casas = Number.isInteger(precisao) && precisao >= 0 ? precisao : 1;
        const fator = Math.pow(10, casas);
        // Mitiga artefatos de ponto flutuante binário (ex: 1.005 * 100 -> 100.5)
        const escalado = Number((valor * fator).toPrecision(12));
        const modoNorm = (modo || "HALF_UP").toUpperCase();

        let inteiro;
        switch (modoNorm) {
            case "DOWN":
                inteiro = Math.trunc(escalado);
                break;
            case "FLOOR":
                inteiro = Math.floor(escalado);
                break;
            case "CEILING":
                inteiro = Math.ceil(escalado);
                break;
            case "HALF_EVEN": {
                const floorVal = Math.floor(escalado);
                const frac = Math.abs(escalado - floorVal);
                if (Math.abs(frac - 0.5) < 1e-10) {
                    inteiro = floorVal % 2 === 0 ? floorVal : floorVal + 1;
                } else {
                    inteiro = Math.round(escalado);
                }
                break;
            }
            case "HALF_UP":
            default:
                inteiro = escalado >= 0
                    ? Math.floor(escalado + 0.5)
                    : Math.ceil(escalado - 0.5);
                break;
        }
        return Number((inteiro / fator).toFixed(casas));
    }

    function resolverVariavel(nome, inputs) {
        if (!inputs || typeof inputs !== "object") {
            throw new ErroDeFormula(`Variável não informada: '${nome}'`);
        }
        if (Object.prototype.hasOwnProperty.call(inputs, nome)) {
            const val = inputs[nome];
            if (val === null || val === undefined || val === "" || Number.isNaN(Number(val))) {
                throw new ErroDeFormula(`Variável não informada: '${nome}'`);
            }
            return Number(val);
        }
        const alvo = nome.toLowerCase();
        for (const chave of Object.keys(inputs)) {
            if (chave.toLowerCase() === alvo) {
                const val = inputs[chave];
                if (val === null || val === undefined || val === "" || Number.isNaN(Number(val))) {
                    throw new ErroDeFormula(`Variável não informada: '${nome}'`);
                }
                return Number(val);
            }
        }
        throw new ErroDeFormula(`Variável não informada: '${nome}'`);
    }

    function formatarExprLimpa(node) {
        switch (node.tipo) {
            case "Numero":
                return String(node.valor);
            case "Texto":
                return `"${escaparTexto(node.valor)}"`;
            case "Variavel":
                return node.nome;
            case "Bloco":
                return node.declaracoes.map(a => `DEFINIR ${a.nome} = ${formatarExprLimpa(a.valor)}`).join("; ") + "; " + formatarExprLimpa(node.resultado);
            case "Caso":
                return "CASO " + node.ramos.map(q => `QUANDO ${formatarExprLimpa(q.condicao)} ENTAO ${formatarExprLimpa(q.resultado)}`).join(" ") + ` SENAO ${formatarExprLimpa(node.senao)} FIM`;
            case "LogicoNao":
                return `NAO (${formatarExprLimpa(node.expr)})`;
            case "Funcao":
                return `${node.nome.toUpperCase()}(${node.args.map(formatarExprLimpa).join(", ")})`;
            default:
                return `${formatarExprLimpa(node.esquerda)} ${OPERADORES[node.tipo] || node.tipo} ${formatarExprLimpa(node.direita)}`;
        }
    }

    function formatarNumPasso(n) {
        return String(Number(n.toFixed(6)));
    }

    function avaliarNo(node, inputs, passos, trilha = null, caminho = "root") {
        switch (node.tipo) {
            case "Numero":
                return node.valor;
            case "Texto":
                if (passos) {
                    passos.push({
                        expressao: "Retorno",
                        resultado: `"${escaparTexto(node.valor)}"`,
                        tipo: "RETORNO"
                    });
                }
                return node.valor;
            case "Variavel":
                return resolverVariavel(node.nome, inputs);
            case "Soma": {
                const res = avaliarNo(node.esquerda, inputs, passos, trilha, caminho) + avaliarNo(node.direita, inputs, passos, trilha, caminho);
                if (passos) passos.push({ expressao: formatarExprLimpa(node), resultado: formatarNumPasso(res), tipo: "OPERACAO" });
                return res;
            }
            case "Subtracao": {
                const res = avaliarNo(node.esquerda, inputs, passos, trilha, caminho) - avaliarNo(node.direita, inputs, passos, trilha, caminho);
                if (passos) passos.push({ expressao: formatarExprLimpa(node), resultado: formatarNumPasso(res), tipo: "OPERACAO" });
                return res;
            }
            case "Multiplicacao": {
                const res = avaliarNo(node.esquerda, inputs, passos, trilha, caminho) * avaliarNo(node.direita, inputs, passos, trilha, caminho);
                if (passos) passos.push({ expressao: formatarExprLimpa(node), resultado: formatarNumPasso(res), tipo: "OPERACAO" });
                return res;
            }
            case "Divisao": {
                const divisor = avaliarNo(node.direita, inputs, passos, trilha, caminho);
                if (divisor === 0) {
                    throw new ErroDeFormula("Divisão por zero na fórmula");
                }
                const esq = avaliarNo(node.esquerda, inputs, passos, trilha, caminho);
                const res = esq / divisor;
                if (passos) passos.push({ expressao: formatarExprLimpa(node), resultado: formatarNumPasso(res), tipo: "OPERACAO" });
                return res;
            }
            case "Maior":
                return avaliarNo(node.esquerda, inputs, passos, trilha, caminho) > avaliarNo(node.direita, inputs, passos, trilha, caminho);
            case "Menor":
                return avaliarNo(node.esquerda, inputs, passos, trilha, caminho) < avaliarNo(node.direita, inputs, passos, trilha, caminho);
            case "MaiorIgual":
                return avaliarNo(node.esquerda, inputs, passos, trilha, caminho) >= avaliarNo(node.direita, inputs, passos, trilha, caminho);
            case "MenorIgual":
                return avaliarNo(node.esquerda, inputs, passos, trilha, caminho) <= avaliarNo(node.direita, inputs, passos, trilha, caminho);
            case "Igual":
                return Math.abs(avaliarNo(node.esquerda, inputs, passos, trilha, caminho) - avaliarNo(node.direita, inputs, passos, trilha, caminho)) < 1e-10;
            case "Diferente":
                return Math.abs(avaliarNo(node.esquerda, inputs, passos, trilha, caminho) - avaliarNo(node.direita, inputs, passos, trilha, caminho)) >= 1e-10;
            case "LogicoE":
                return Boolean(avaliarNo(node.esquerda, inputs, passos, trilha, caminho)) && Boolean(avaliarNo(node.direita, inputs, passos, trilha, caminho));
            case "LogicoOu":
                return Boolean(avaliarNo(node.esquerda, inputs, passos, trilha, caminho)) || Boolean(avaliarNo(node.direita, inputs, passos, trilha, caminho));
            case "LogicoNao":
                return !Boolean(avaliarNo(node.expr, inputs, passos, trilha, caminho));
            case "Bloco": {
                const ctxLocal = Object.assign({}, inputs || {});
                for (let i = 0; i < node.declaracoes.length; i++) {
                    const attr = node.declaracoes[i];
                    const defPath = `${caminho}.def[${i}]`;
                    const val = avaliarNo(attr.valor, ctxLocal, passos, trilha, defPath);
                    ctxLocal[attr.nome] = val;
                    if (trilha) {
                        trilha.variaveis[defPath] = formatarNumPasso(val);
                    }
                    if (passos) {
                        passos.push({
                            expressao: `DEFINIR ${attr.nome} = ${formatarExprLimpa(attr.valor)}`,
                            resultado: formatarNumPasso(val),
                            tipo: "VARIAVEL"
                        });
                    }
                }
                return avaliarNo(node.resultado, ctxLocal, passos, trilha, `${caminho}.res`);
            }
            case "Caso": {
                for (let i = 0; i < node.ramos.length; i++) {
                    const ramo = node.ramos[i];
                    const condKey = `${caminho}.q[${i}]`;
                    const cond = Boolean(avaliarNo(ramo.condicao, inputs, passos, trilha, `${condKey}.cond`));
                    if (trilha) {
                        trilha.condicoes[condKey] = cond;
                    }
                    if (passos) {
                        passos.push({
                            expressao: `Quando: ${formatarExprLimpa(ramo.condicao)}`,
                            resultado: cond ? "VERDADEIRO → ramo selecionado" : "FALSO → próximo ramo",
                            tipo: "CONDICAO"
                        });
                    }
                    if (cond) {
                        const ramoPath = `${condKey}.t`;
                        if (trilha) {
                            trilha.caminhosAtivos.push(ramoPath);
                        }
                        return avaliarNo(ramo.resultado, inputs, passos, trilha, ramoPath);
                    }
                }
                const senaoPath = `${caminho}.else`;
                if (trilha) {
                    trilha.caminhosAtivos.push(senaoPath);
                }
                return avaliarNo(node.senao, inputs, passos, trilha, senaoPath);
            }
            case "Funcao": {
                const fn = node.nome.toLowerCase();
                if (fn === "if" || fn === "se") {
                    const cond = Boolean(avaliarNo(node.args[0], inputs, passos, trilha, `${caminho}.cond`));
                    const proxCaminho = cond ? `${caminho}.t` : `${caminho}.f`;
                    if (trilha) {
                        trilha.condicoes[caminho] = cond;
                        trilha.caminhosAtivos.push(proxCaminho);
                    }
                    if (passos) {
                        passos.push({
                            expressao: `Condição: ${formatarExprLimpa(node.args[0])}`,
                            resultado: cond ? "VERDADEIRO → ramo verdadeiro" : "FALSO → ramo falso",
                            tipo: "CONDICAO"
                        });
                    }
                    return cond
                        ? avaliarNo(node.args[1], inputs, passos, trilha, proxCaminho)
                        : avaliarNo(node.args[2], inputs, passos, trilha, proxCaminho);
                }
                let res;
                if (fn === "media") {
                    const soma = node.args.reduce((acc, arg) => acc + avaliarNo(arg, inputs, passos, trilha, caminho), 0);
                    res = soma / node.args.length;
                } else if (fn === "soma" || fn === "sum") {
                    res = node.args.reduce((acc, arg) => acc + avaliarNo(arg, inputs, passos, trilha, caminho), 0);
                } else if (fn === "limitar" || fn === "clamp") {
                    const val = avaliarNo(node.args[0], inputs, passos, trilha, caminho);
                    const minVal = avaliarNo(node.args[1], inputs, passos, trilha, caminho);
                    const maxVal = avaliarNo(node.args[2], inputs, passos, trilha, caminho);
                    res = Math.max(minVal, Math.min(maxVal, val));
                } else if (fn === "media_maiores") {
                    const qtd = Math.round(avaliarNo(node.args[0], inputs, passos, trilha, caminho));
                    if (qtd <= 0) {
                        throw new ErroDeFormula("A quantidade em MEDIA_MAIORES deve ser maior que zero");
                    }
                    const valores = node.args.slice(1).map(arg => avaliarNo(arg, inputs, passos, trilha, caminho));
                    valores.sort((a, b) => b - a);
                    const n = Math.min(qtd, valores.length);
                    const soma = valores.slice(0, n).reduce((acc, v) => acc + v, 0);
                    res = soma / n;
                } else if (fn === "media_ponderada") {
                    let somaPonderada = 0;
                    let somaPesos = 0;
                    for (let i = 0; i < node.args.length; i += 2) {
                        const val = avaliarNo(node.args[i], inputs, passos, trilha, caminho);
                        const peso = avaliarNo(node.args[i + 1], inputs, passos, trilha, caminho);
                        somaPonderada += val * peso;
                        somaPesos += peso;
                    }
                    if (somaPesos === 0) {
                        throw new ErroDeFormula("Divisão por zero na soma de pesos de MEDIA_PONDERADA");
                    }
                    res = somaPonderada / somaPesos;
                } else if (fn === "min" || fn === "minimo" || fn === "mínimo" || fn === "menor") {
                    res = Math.min(...node.args.map(arg => avaliarNo(arg, inputs, passos, trilha, caminho)));
                } else if (fn === "max" || fn === "maximo" || fn === "máximo" || fn === "maior") {
                    res = Math.max(...node.args.map(arg => avaliarNo(arg, inputs, passos, trilha, caminho)));
                } else if (fn === "se_vazio") {
                    try {
                        const val = avaliarNo(node.args[0], inputs, passos, trilha, caminho);
                        if (val === null || val === undefined || Number.isNaN(val)) {
                            res = avaliarNo(node.args[1], inputs, passos, trilha, caminho);
                        } else {
                            res = val;
                        }
                    } catch (_e) {
                        res = avaliarNo(node.args[1], inputs, passos, trilha, caminho);
                    }
                } else if (fn === "round" || fn === "arred") {
                    const val = avaliarNo(node.args[0], inputs, passos, trilha, caminho);
                    const casas = node.args.length > 1 ? Math.round(avaliarNo(node.args[1], inputs, passos, trilha, caminho)) : 0;
                    res = arredondar(val, casas, "HALF_UP");
                } else {
                    throw new ErroDeFormula(`A função '${node.nome}' não existe`);
                }
                if (passos) {
                    passos.push({ expressao: formatarExprLimpa(node), resultado: formatarNumPasso(res), tipo: "FUNCAO" });
                }
                return res;
            }
            default:
                throw new ErroDeFormula(`Nó AST desconhecido: ${node.tipo}`);
        }
    }

    // ---------------------------------------------------------------
    // API pública
    // ---------------------------------------------------------------

    function validarFormula(formula) {
        try {
            const tokens = new Lexer(formula).tokens();
            const ast = new Parser(tokens).parse();
            const tipoSaida = inferirTipo(ast);
            const variaveis = new Set();
            coletarVariaveis(ast, variaveis);
            return {
                valida: true,
                descricao: descrever(ast),
                variaveis: Array.from(variaveis),
                ast,
                tipoSaida,
                literaisTexto: coletarLiteraisTexto(ast)
            };
        } catch (erro) {
            if (erro instanceof ErroDeFormula) {
                return { valida: false, erro: erro.message };
            }
            throw erro;
        }
    }

    function avaliarFormula(formula, inputs, roundingPolicy) {
        try {
            const tokens = new Lexer(formula).tokens();
            const ast = new Parser(tokens).parse();
            const tipoSaida = inferirTipo(ast);
            const passos = [];
            const trilha = { variaveis: {}, condicoes: {}, caminhosAtivos: [] };
            const bruto = avaliarNo(ast, inputs || {}, passos, trilha, "root");
            if (tipoSaida === "TEXT") {
                if (typeof bruto !== "string") {
                    throw new ErroDeFormula("A expressão não resultou em um valor textual válido");
                }
                return {
                    ok: true,
                    tipoSaida: "TEXT",
                    resultType: "CATEGORICAL",
                    resultado: null,
                    resultadoTexto: bruto,
                    passos,
                    trilha
                };
            }
            if (typeof bruto !== "number" || !Number.isFinite(bruto)) {
                throw new ErroDeFormula("A expressão não resultou em um valor numérico válido");
            }
            const precisao = roundingPolicy && roundingPolicy.precision !== undefined ? Number(roundingPolicy.precision) : 1;
            const modo = roundingPolicy && roundingPolicy.mode ? roundingPolicy.mode : "HALF_UP";
            const finalVal = arredondar(bruto, precisao, modo);
            if (Math.abs(bruto - finalVal) > 1e-9 || passos.length === 0) {
                passos.push({
                    expressao: `Arredondamento (${precisao} casa(s), ${modo})`,
                    resultado: `${formatarNumPasso(bruto)} → ${finalVal}`,
                    tipo: "ARREDONDAMENTO"
                });
            }
            return {
                ok: true,
                tipoSaida: "NUMERIC",
                resultType: "NUMERIC",
                resultado: finalVal,
                resultadoTexto: null,
                passos,
                trilha
            };
        } catch (erro) {
            if (erro instanceof ErroDeFormula) {
                return { ok: false, erro: erro.message };
            }
            throw erro;
        }
    }

    function calcularNotaNecessaria(formula, inputs, targetVar, targetGrade, minVal, maxVal, roundingPolicy) {
        try {
            const tokens = new Lexer(formula).tokens();
            const ast = new Parser(tokens).parse();
            if (inferirTipo(ast) === "TEXT") {
                throw new ErroDeFormula("A fórmula produz saída textual e não pode ser avaliada como valor numérico");
            }
            const min = minVal !== undefined && minVal !== null ? Number(minVal) : 0;
            const max = maxVal !== undefined && maxVal !== null ? Number(maxVal) : 10;
            const meta = Number(targetGrade);
            const precisao = roundingPolicy && roundingPolicy.precision !== undefined ? Number(roundingPolicy.precision) : 1;
            const modo = roundingPolicy && roundingPolicy.mode ? roundingPolicy.mode : "HALF_UP";

            const avaliarCom = (val) => {
                const ctx = Object.assign({}, inputs || {}, { [targetVar]: val });
                const bruto = avaliarNo(ast, ctx, null);
                return arredondar(bruto, precisao, modo);
            };

            const notaComMinimo = avaliarCom(min);
            const notaComMaximo = avaliarCom(max);

            if (notaComMinimo >= meta) {
                return {
                    alcancavel: true,
                    jaAtingida: true,
                    notaNecessaria: min,
                    notaComMinimo,
                    notaComMaximo,
                    mensagem: `Meta ${meta} já atingida mesmo com ${min} em ${targetVar} (nota final: ${notaComMinimo}).`
                };
            }

            for (let x = Math.round(min * 10); x <= Math.round(max * 10); x++) {
                const candidato = x / 10;
                if (avaliarCom(candidato) >= meta) {
                    return {
                        alcancavel: true,
                        jaAtingida: false,
                        notaNecessaria: candidato,
                        notaComMinimo,
                        notaComMaximo,
                        mensagem: `Precisa tirar pelo menos ${candidato} em ${targetVar} para atingir ${meta}.`
                    };
                }
            }

            return {
                alcancavel: false,
                jaAtingida: false,
                notaNecessaria: null,
                notaComMinimo,
                notaComMaximo,
                mensagem: `Meta ${meta} inalcançável: mesmo tirando ${max} em ${targetVar}, a nota final seria ${notaComMaximo}.`
            };
        } catch (erro) {
            return {
                alcancavel: false,
                jaAtingida: false,
                notaNecessaria: null,
                notaComMinimo: null,
                notaComMaximo: null,
                mensagem: `Erro ao calcular meta: ${erro.message}`
            };
        }
    }

    return { validarFormula, avaliarFormula, calcularNotaNecessaria };
});
