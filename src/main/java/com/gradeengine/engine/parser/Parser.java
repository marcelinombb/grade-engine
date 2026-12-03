package com.gradeengine.engine.parser;

import com.gradeengine.engine.ast.Expr;
import com.gradeengine.engine.functions.CatalogoDeFuncoes;
import com.gradeengine.engine.functions.Funcao;
import com.gradeengine.engine.lexer.TipoToken;
import com.gradeengine.engine.lexer.Token;

import java.util.ArrayList;
import java.util.List;

public final class Parser {

    private static final int PROFUNDIDADE_MAXIMA = 200;

    private final List<Token> tokens;
    private final CatalogoDeFuncoes catalogo;
    private int cursor = 0;
    private int profundidadeAtual = 0;
    public Parser(List<Token> tokens) {
        this(tokens, CatalogoDeFuncoes.padrao());
    }
    public Parser(List<Token> tokens, CatalogoDeFuncoes catalogo) {
        this.tokens = tokens;
        this.catalogo = catalogo != null ? catalogo : CatalogoDeFuncoes.padrao();
    }

    public Expr parse() throws ErroDeParse {
        Expr expr = bloco();
        if (aindaFaltamTokens()) {
            throw new ErroDeParse.ExpressaoInvalida();
        }
        return expr;
    }

    private Expr bloco() throws ErroDeParse {
        List<Expr.Atribuicao> declaracoes = new ArrayList<>();
        while (peek() != null && peek().is(TipoToken.DEFINIR)) {
            advance(); // consome DEFINIR
            Token idTok = peek();
            if (idTok == null || !idTok.is(TipoToken.IDENTIFICADOR)) {
                throw new ErroDeParse.ArgumentoInvalido("Esperado nome de variável após DEFINIR");
            }
            String nomeVar = idTok.texto();
            advance();

            Token igualTok = peek();
            if (igualTok == null || !igualTok.is(TipoToken.IGUAL)) {
                throw new ErroDeParse.ArgumentoInvalido("Esperado '=' após 'DEFINIR " + nomeVar + "'");
            }
            advance(); // consome '='

            Expr valor = logicaOu();
            declaracoes.add(new Expr.Atribuicao(nomeVar, valor));
        }

        if (peek() != null && peek().is(TipoToken.RETORNAR)) {
            advance(); // consome RETORNAR opcional
            Token aposRetornar = peek();
            if (aposRetornar == null || aposRetornar.is(TipoToken.SENAO) || aposRetornar.is(TipoToken.QUANDO) || aposRetornar.is(TipoToken.FIM)) {
                throw new ErroDeParse.ArgumentoInvalido("Esperada expressão após RETORNAR");
            }
        }

        Expr resultado = logicaOu();
        if (declaracoes.isEmpty()) {
            return resultado;
        }
        return new Expr.Bloco(List.copyOf(declaracoes), resultado);
    }

    private Expr parseBlocoSe(boolean consumirFim) throws ErroDeParse {
        Expr condicao = logicaOu();
        if (!Expr.isComparacao(condicao)) {
            throw new ErroDeParse.ArgumentoInvalido("A condição após SE deve ser uma comparação");
        }

        Token entaoTok = peek();
        if (entaoTok == null || !entaoTok.is(TipoToken.ENTAO)) {
            throw new ErroDeParse.ArgumentoInvalido("Esperado ENTAO após a condição do SE");
        }
        advance(); // consome ENTAO

        Expr ramoVerdadeiro = bloco();

        Token senaoTok = peek();
        if (senaoTok == null || !senaoTok.is(TipoToken.SENAO)) {
            throw new ErroDeParse.ArgumentoInvalido("Esperado SENAO no bloco SE ... ENTAO");
        }
        advance(); // consome SENAO

        Expr ramoFalso;
        Token prox = peek();
        if (prox != null && prox.is(TipoToken.IDENTIFICADOR)
            && ("se".equalsIgnoreCase(prox.texto()) || "if".equalsIgnoreCase(prox.texto()))
            && !(cursor + 1 < tokens.size() && tokens.get(cursor + 1).is(TipoToken.PARENTESE_ESQ))) {
            advance(); // consome SE de SENAO SE
            ramoFalso = parseBlocoSe(false);
        } else {
            ramoFalso = bloco();
        }

        if (consumirFim && peek() != null && peek().is(TipoToken.FIM)) {
            advance(); // consome FIM opcional
        }

        return new Expr.Funcao("se", List.of(condicao, ramoVerdadeiro, ramoFalso));
    }

    private Expr parseBlocoCaso() throws ErroDeParse {
        List<Expr.Quando> ramos = new ArrayList<>();
        while (peek() != null && peek().is(TipoToken.QUANDO)) {
            advance(); // consome QUANDO
            Expr condicao = logicaOu();
            if (!Expr.isComparacao(condicao)) {
                throw new ErroDeParse.ArgumentoInvalido("A condição após QUANDO deve ser uma comparação");
            }

            Token entaoTok = peek();
            if (entaoTok == null || !entaoTok.is(TipoToken.ENTAO)) {
                throw new ErroDeParse.ArgumentoInvalido("Esperado ENTAO após a condição do QUANDO");
            }
            advance(); // consome ENTAO

            Expr resultado = bloco();
            ramos.add(new Expr.Quando(condicao, resultado));
        }

        if (ramos.isEmpty()) {
            throw new ErroDeParse.ArgumentoInvalido("Esperado ao menos um ramo QUANDO após CASO");
        }

        Token senaoTok = peek();
        if (senaoTok == null || !senaoTok.is(TipoToken.SENAO)) {
            throw new ErroDeParse.ArgumentoInvalido("Esperado SENAO no bloco CASO ... QUANDO");
        }
        advance(); // consome SENAO

        Expr senao = bloco();

        if (peek() != null && peek().is(TipoToken.FIM)) {
            advance(); // consome FIM opcional
        }

        return new Expr.Caso(List.copyOf(ramos), senao);
    }

    private Expr fator() throws ErroDeParse {
        profundidadeAtual++;
        if (profundidadeAtual > PROFUNDIDADE_MAXIMA) {
            throw new ErroDeParse.ProfundidadeExcedida(PROFUNDIDADE_MAXIMA);
        }
        try {
            return fatorSemLimite();
        } finally {
            profundidadeAtual--;
        }
    }

    private Expr fatorSemLimite() throws ErroDeParse {
        Token atual = peek();
        if (atual == null) {
            throw new ErroDeParse.ExpressaoInvalida();
        }

        if (atual.is(TipoToken.NUMERO)) {
            advance();
            return new Expr.Numero(atual.valorNumero());
        }

        if (atual.is(TipoToken.TEXTO)) {
            advance();
            return new Expr.Texto(atual.texto());
        }

        if (atual.is(TipoToken.CASO)) {
            advance();
            return parseBlocoCaso();
        }

        if (atual.is(TipoToken.IDENTIFICADOR)) {
            advance();
            String nome = atual.texto();
            String nomeNormalizado = nome.toLowerCase(java.util.Locale.ROOT);
            Token proximo = peek();

            if (proximo != null && proximo.is(TipoToken.PARENTESE_ESQ)) {
                Funcao funcao = catalogo.buscar(nomeNormalizado)
                    .orElseThrow(() -> new ErroDeParse.FuncaoInvalida(nome));

                Expr.Funcao chamada = consumeFunction(nomeNormalizado);
                funcao.validarParse(chamada.args());
                return chamada;
            }

            if ("se".equals(nomeNormalizado) || "if".equals(nomeNormalizado)) {
                return parseBlocoSe(true);
            }

            return new Expr.Variavel(nome);
        }

        if (atual.is(TipoToken.PARENTESE_ESQ)) {
            advance();
            Expr expr = logicaOu();
            Token fechamento = peek();
            if (fechamento != null && fechamento.is(TipoToken.PARENTESE_DIR)) {
                advance();
                return expr;
            }
            throw new ErroDeParse.ParenteseNaoFechado();
        }

        throw new ErroDeParse.ExpressaoInvalida();
    }

    private Expr expressao() throws ErroDeParse {
        Expr esquerda = termo();

        while (true) {
            Token atual = peek();
            if (atual == null) break;

            if (atual.is(TipoToken.MAIS)) {
                advance();
                esquerda = new Expr.Soma(esquerda, termo());
            } else if (atual.is(TipoToken.MENOS)) {
                advance();
                esquerda = new Expr.Subtracao(esquerda, termo());
            } else {
                break;
            }
        }

        return esquerda;
    }

    private Expr logicaOu() throws ErroDeParse {
        Expr esquerda = logicaE();

        while (true) {
            Token atual = peek();
            if (atual != null && atual.is(TipoToken.OU)) {
                advance();
                esquerda = new Expr.LogicoOu(esquerda, logicaE());
            } else {
                break;
            }
        }

        return esquerda;
    }

    private Expr logicaE() throws ErroDeParse {
        Expr esquerda = logicaNao();

        while (true) {
            Token atual = peek();
            if (atual != null && atual.is(TipoToken.E)) {
                advance();
                esquerda = new Expr.LogicoE(esquerda, logicaNao());
            } else {
                break;
            }
        }

        return esquerda;
    }

    private Expr logicaNao() throws ErroDeParse {
        Token atual = peek();
        if (atual != null && atual.is(TipoToken.NAO)) {
            advance();
            return new Expr.LogicoNao(logicaNao());
        }
        return comparacao();
    }

    private Expr comparacao() throws ErroDeParse {
        Expr esquerda = expressao();
        Token atual = peek();

        if (atual == null) {
            return esquerda;
        }

        return switch (atual.tipo()) {
            case MAIOR -> {
                advance();
                yield new Expr.Maior(esquerda, expressao());
            }
            case MENOR -> {
                advance();
                yield new Expr.Menor(esquerda, expressao());
            }
            case MAIOR_IGUAL -> {
                advance();
                yield new Expr.MaiorIgual(esquerda, expressao());
            }
            case MENOR_IGUAL -> {
                advance();
                yield new Expr.MenorIgual(esquerda, expressao());
            }
            case IGUAL -> {
                advance();
                yield new Expr.Igual(esquerda, expressao());
            }
            case DIFERENTE -> {
                advance();
                yield new Expr.Diferente(esquerda, expressao());
            }
            default -> esquerda;
        };
    }

    private Expr termo() throws ErroDeParse {
        Expr esquerda = fator();

        while (true) {
            Token atual = peek();
            if (atual == null) break;

            if (atual.is(TipoToken.ASTERISCO)) {
                advance();
                esquerda = new Expr.Multiplicacao(esquerda, fator());
            } else if (atual.is(TipoToken.BARRA)) {
                advance();
                esquerda = new Expr.Divisao(esquerda, fator());
            } else {
                break;
            }
        }

        return esquerda;
    }

    boolean aindaFaltamTokens() {
        return cursor < tokens.size();
    }

    private Expr.Funcao consumeFunction(String nome) throws ErroDeParse {
        List<Expr> params = new ArrayList<>();
        advance(); // consome o '('

        Token atual = peek();
        if (atual != null && atual.is(TipoToken.PARENTESE_DIR)) {
            advance();
            return new Expr.Funcao(nome, params);
        }

        while (true) {
            params.add(logicaOu());

            Token separador = peek();
            if (separador != null && separador.is(TipoToken.VIRGULA)) {
                advance();
                continue;
            }
            if (separador != null && separador.is(TipoToken.PARENTESE_DIR)) {
                advance();
                break;
            }
            throw new ErroDeParse.ParenteseNaoFechado();
        }

        return new Expr.Funcao(nome, params);
    }

    Token peek() {
        if (cursor >= tokens.size()) {
            return null;
        }
        return tokens.get(cursor);
    }

    Token advance() {
        if (cursor >= tokens.size()) {
            return null;
        }
        return tokens.get(cursor++);
    }
}
