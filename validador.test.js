/**
 * Suíte de paridade do validador client-side (validador.js).
 *
 * Executar com o runner nativo do Node 20+ (zero dependências):
 *   node --test validador.test.js
 *
 * Garante que a gramática JavaScript permaneça equivalente ao motor Java
 * (AGENTS.md §4) e que as cópias distribuídas do arquivo estejam sincronizadas.
 */
"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");

const { validarFormula, avaliarFormula, calcularNotaNecessaria } = require("./validador.js");

const RP1 = { precision: 1, mode: "HALF_UP" };
const avaliar = (formula, inputs = {}, rp = RP1) => {
    const res = avaliarFormula(formula, inputs, rp);
    assert.equal(res.ok, true, `Falha ao avaliar "${formula}": ${res.erro}`);
    return res.resultado;
};
const invalida = (formula) => {
    const res = validarFormula(formula);
    assert.equal(res.valida, false, `Esperava fórmula inválida: "${formula}"`);
    return res.erro;
};

test("sincronia: cópias distribuídas do validador são idênticas à fonte", () => {
    const fonte = fs.readFileSync(path.join(__dirname, "validador.js"), "utf8");
    const copias = [
        "frontend/public/validador.js",
        "src/main/resources/static/validador.js",
        "docs/validador.js"
    ];
    for (const rel of copias) {
        const conteudo = fs.readFileSync(path.join(__dirname, rel), "utf8");
        assert.equal(conteudo, fonte, `${rel} está dessincronizado — rode: cp validador.js ${rel}`);
    }
});

test("aritmética, precedência e parênteses", () => {
    assert.equal(avaliar("1 + 2 * 3"), 7);
    assert.equal(avaliar("(1 + 2) * 3"), 9);
    assert.equal(avaliar("10 / 4", {}, { precision: 2, mode: "HALF_UP" }), 2.5);
});

test("variáveis são resolvidas sem diferenciar maiúsculas", () => {
    assert.equal(avaliar("p1 + P2", { P1: 3, p2: 4 }), 7);
});

test("funções do catálogo e aliases PT-BR", () => {
    const ctx = { P1: 4, P2: 8, P3: 9, BONUS: 3 };
    assert.equal(avaliar("MEDIA(P1, P2)", ctx), 6);
    assert.equal(avaliar("SOMA(P1, P2, P3)", ctx), 21);
    assert.equal(avaliar("LIMITAR(P3 + BONUS, 0, 10)", ctx), 10);
    assert.equal(avaliar("CLAMP(P1 - 10, 0, 10)", ctx), 0);
    assert.equal(avaliar("MEDIA_MAIORES(2, P1, P2, P3)", ctx), 8.5);
    assert.equal(avaliar("MEDIA_PONDERADA(P1, 2, P2, 3)", ctx), 6.4);
    for (const fn of ["MIN", "MINIMO", "MÍNIMO", "MENOR"]) assert.equal(avaliar(`${fn}(P1, P2)`, ctx), 4);
    for (const fn of ["MAX", "MAXIMO", "MÁXIMO", "MAIOR"]) assert.equal(avaliar(`${fn}(P1, P2)`, ctx), 8);
    assert.equal(avaliar("ARRED(7.456, 2)", {}, { precision: 2, mode: "HALF_UP" }), 7.46);
    assert.equal(avaliar("SE_VAZIO(REC, 5)"), 5);
});

test("condicionais, lógicos E/OU/NAO", () => {
    const f = "SE(MEDIA(N1, N2) >= 6 E FREQ >= 75, MEDIA(N1, N2), 0)";
    assert.equal(avaliar(f, { N1: 7, N2: 8, FREQ: 80 }), 7.5);
    assert.equal(avaliar(f, { N1: 9, N2: 9, FREQ: 70 }), 0);
    assert.equal(avaliar("SE(N1 >= 9 OU N2 >= 9, 10, 0)", { N1: 5, N2: 9.5 }), 10);
    assert.equal(avaliar("SE NAO (FREQ >= 75) ENTAO 0 SENAO 10 FIM", { FREQ: 60 }), 0);
});

test("facilidades: comentários // e porcentagem literal", () => {
    const f = "// Resolução 14/2026\nP1 * 30% + P2 * 70%";
    assert.equal(avaliar(f, { P1: 10, P2: 5 }), 6.5);
});

test("Portugol: DEFINIR, SENAO SE e RETORNAR com escopo local", () => {
    const f = `
        DEFINIR media = MEDIA_PONDERADA(P1, 2, P2, 3)
        SE FREQ < 75 ENTAO
          RETORNAR 0
        SENAO SE media >= 7 ENTAO
          RETORNAR media
        SENAO
          DEFINIR pos = MEDIA(media, SE_VAZIO(EXAME, 0))
          RETORNAR MAIOR(media, pos)
        FIM`;
    const v = validarFormula(f);
    assert.equal(v.valida, true, v.erro);
    assert.deepEqual(v.variaveis, ["P1", "P2", "FREQ", "EXAME"]);
    assert.equal(avaliar(f, { P1: 8, P2: 8, FREQ: 60 }), 0);
    assert.equal(avaliar(f, { P1: 8, P2: 8, FREQ: 90 }), 8);
    assert.equal(avaliar(f, { P1: 5, P2: 5, FREQ: 90, EXAME: 9 }), 7);
    assert.equal(avaliar(f, { P1: 5, P2: 5, FREQ: 90, EXAME: 1 }), 5);
});

test("erros de sintaxe e aridade são rejeitados", () => {
    invalida("P1 +");
    invalida("P1 @ P2");
    invalida("MIN()");
    invalida("FUNCAO_INEXISTENTE(1)");
    invalida("SE(P1, 1, 2)");
    invalida("LIMITAR(1, 2)");
    invalida("MEDIA_PONDERADA(P1, 2, P2)");
    invalida("(P1 + P2");
    invalida("DEFINIR x = 5\nRETORNAR");
    invalida("SE N1 >= 6 ENTAO RETORNAR SENAO 0 FIM");
    invalida("SE N1 >= 6 ENTAO 1 FIM");
});

test("proteção de profundidade máxima (200 níveis)", () => {
    const profunda = "(".repeat(500) + "1" + ")".repeat(500);
    assert.match(invalida(profunda), /profundidade máxima/);
});

test("erros de cálculo retornam ok=false sem lançar exceção", () => {
    assert.equal(avaliarFormula("P1 / 0", { P1: 1 }, RP1).ok, false);
    assert.equal(avaliarFormula("P1 + P2", { P1: 1 }, RP1).ok, false);
});

test("política de arredondamento", () => {
    assert.equal(avaliar("6.65", {}, { precision: 1, mode: "HALF_UP" }), 6.7);
    assert.equal(avaliar("6.65", {}, { precision: 1, mode: "DOWN" }), 6.6);
    assert.equal(avaliar("6.25", {}, { precision: 1, mode: "HALF_EVEN" }), 6.2);
    assert.equal(avaliar("6.21", {}, { precision: 1, mode: "CEILING" }), 6.3);
});

test("simulador de meta 'Quanto falta para passar?'", () => {
    const f = "SE(MEDIA(N1, N2) >= 6, MEDIA(N1, N2), MEDIA(MEDIA(N1, N2), SE_VAZIO(REC, 0)))";
    const res = calcularNotaNecessaria(f, { N1: 4, N2: 4 }, "REC", 6, 0, 10, RP1);
    assert.equal(res.alcancavel, true);
    assert.equal(res.notaNecessaria, 7.9);

    const impossivel = calcularNotaNecessaria("MEDIA(N1, REC)", { N1: 0 }, "REC", 9, 0, 10, RP1);
    assert.equal(impossivel.alcancavel, false);
});

test("passo a passo do cálculo registra variáveis e condições", () => {
    const res = avaliarFormula("DEFINIR m = MEDIA(N1, N2)\nSE m >= 6 ENTAO m SENAO 0 FIM", { N1: 7, N2: 8 }, RP1);
    assert.ok(res.passos.some(p => p.tipo === "VARIAVEL" && p.expressao.startsWith("DEFINIR m")));
    assert.ok(res.passos.some(p => p.tipo === "CONDICAO"));
});

test("validarFormula expõe AST com flag de porcentagem", () => {
    const res = validarFormula("P1 * 30% + P2 * 70%");
    assert.equal(res.valida, true);
    assert.equal(res.ast.tipo, "Soma");
    assert.equal(res.ast.esquerda.direita.porcentagem, true);
    assert.equal(res.ast.esquerda.direita.valor, 0.3);
});

test("avaliarFormula retorna trilha estruturada por caminho da AST", () => {
    const f = `
        DEFINIR media_provas = MEDIA_PONDERADA(P1, 2, P2, 3)
        DEFINIR nota_bonus = LIMITAR(media_provas + SE_VAZIO(BONUS, 0), 0, 10)
        SE FREQ < 75 ENTAO
          RETORNAR 0
        SENAO SE nota_bonus >= 7 ENTAO
          RETORNAR nota_bonus
        SENAO
          DEFINIR pos = MEDIA(nota_bonus, SE_VAZIO(EXAME, 0))
          RETORNAR MAIOR(nota_bonus, pos)
        FIM
    `;
    const r = avaliarFormula(f, { P1: 5, P2: 5, BONUS: 0.5, FREQ: 80, EXAME: 7.5 }, RP1);
    assert.equal(r.ok, true);
    assert.equal(r.resultado, 6.5);
    assert.equal(r.trilha.variaveis["root.def[0]"], "5");
    assert.equal(r.trilha.variaveis["root.def[1]"], "5.5");
    assert.equal(r.trilha.variaveis["root.res.f.f.def[0]"], "6.5");
    assert.equal(r.trilha.condicoes["root.res"], false);
    assert.equal(r.trilha.condicoes["root.res.f"], false);
    assert.deepEqual(r.trilha.caminhosAtivos, ["root.res.f", "root.res.f.f"]);
});
