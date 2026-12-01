package com.gradeengine.engine.lexer;

import com.gradeengine.api.*;
import com.gradeengine.engine.ast.*;
import com.gradeengine.engine.functions.*;
import com.gradeengine.engine.interpreter.*;
import com.gradeengine.engine.io.*;
import com.gradeengine.engine.parser.*;
import com.gradeengine.engine.validator.*;
import com.gradeengine.formula.application.*;
import com.gradeengine.formula.config.*;
import com.gradeengine.formula.domain.*;
import com.gradeengine.formula.infrastructure.persistence.*;

public record Token(TipoToken tipo, String texto, double valorNumero) {

    public static final Token MAIS = new Token(TipoToken.MAIS, "+", 0.0);
    public static final Token MENOS = new Token(TipoToken.MENOS, "-", 0.0);
    public static final Token ASTERISCO = new Token(TipoToken.ASTERISCO, "*", 0.0);
    public static final Token BARRA = new Token(TipoToken.BARRA, "/", 0.0);
    public static final Token PARENTESE_ESQ = new Token(TipoToken.PARENTESE_ESQ, "(", 0.0);
    public static final Token PARENTESE_DIR = new Token(TipoToken.PARENTESE_DIR, ")", 0.0);
    public static final Token VIRGULA = new Token(TipoToken.VIRGULA, ",", 0.0);
    public static final Token MAIOR = new Token(TipoToken.MAIOR, ">", 0.0);
    public static final Token MENOR = new Token(TipoToken.MENOR, "<", 0.0);
    public static final Token MAIOR_IGUAL = new Token(TipoToken.MAIOR_IGUAL, ">=", 0.0);
    public static final Token MENOR_IGUAL = new Token(TipoToken.MENOR_IGUAL, "<=", 0.0);
    public static final Token IGUAL = new Token(TipoToken.IGUAL, "=", 0.0);
    public static final Token DIFERENTE = new Token(TipoToken.DIFERENTE, "!", 0.0);
    public static final Token E = new Token(TipoToken.E, "&", 0.0);
    public static final Token OU = new Token(TipoToken.OU, "|", 0.0);
    public static final Token NAO = new Token(TipoToken.NAO, "NAO", 0.0);
    public static final Token DEFINIR = new Token(TipoToken.DEFINIR, "DEFINIR", 0.0);
    public static final Token RETORNAR = new Token(TipoToken.RETORNAR, "RETORNAR", 0.0);
    public static final Token ENTAO = new Token(TipoToken.ENTAO, "ENTAO", 0.0);
    public static final Token SENAO = new Token(TipoToken.SENAO, "SENAO", 0.0);
    public static final Token FIM = new Token(TipoToken.FIM, "FIM", 0.0);

    // Aliases para compatibilidade / ergonomia
    public static final Token PLUS = MAIS;
    public static final Token MINUS = MENOS;
    public static final Token STAR = ASTERISCO;
    public static final Token SLASH = BARRA;
    public static final Token LEFT_PAREN = PARENTESE_ESQ;
    public static final Token RIGHT_PAREN = PARENTESE_DIR;
    public static final Token COMMA = VIRGULA;
    public static final Token GREATER = MAIOR;
    public static final Token LESS = MENOR;
    public static final Token GREATER_EQ = MAIOR_IGUAL;
    public static final Token LESS_EQ = MENOR_IGUAL;
    public static final Token EQUAL = IGUAL;
    public static final Token NOT_EQUAL = DIFERENTE;
    public static final Token AND = E;
    public static final Token OR = OU;

    public Token(TipoToken tipo, String texto) {
        this(tipo, texto, 0.0);
    }

    public static Token numero(double valor) {
        return new Token(TipoToken.NUMERO, String.valueOf(valor), valor);
    }

    public static Token number(double valor) {
        return numero(valor);
    }

    public static Token identificador(String nome) {
        return new Token(TipoToken.IDENTIFICADOR, nome, 0.0);
    }

    public static Token ident(String nome) {
        return identificador(nome);
    }

    public boolean is(TipoToken tipoDesejado) {
        return this.tipo == tipoDesejado;
    }

    public static String display(Token token) {
        return token != null ? token.texto() : "";
    }
}
