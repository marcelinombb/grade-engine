package com.gradeengine.engine.lexer;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class Lexer {

    private final String input;
    private int cursor = 0;
    public Lexer(String input) {
        this.input = input;
    }

    public Optional<Token> nextToken() throws ErroLexico {
        return Optional.ofNullable(proximoToken());
    }

    Token proximoToken() throws ErroLexico {
        while (cursor < input.length()) {
            char chr = input.charAt(cursor++);

            switch (chr) {
                case ' ', '\n', '\t', '\r', ';' -> {
                    continue;
                }
                case '+' -> { return Token.MAIS; }
                case '-' -> { return Token.MENOS; }
                case '*' -> { return Token.ASTERISCO; }
                case '/' -> {
                    if (cursor < input.length() && input.charAt(cursor) == '/') {
                        cursor++;
                        while (cursor < input.length() && input.charAt(cursor) != '\n') {
                            cursor++;
                        }
                        continue;
                    }
                    return Token.BARRA;
                }
                case '(' -> { return Token.PARENTESE_ESQ; }
                case ')' -> { return Token.PARENTESE_DIR; }
                case ',' -> { return Token.VIRGULA; }
                case '|' -> {
                    if (cursor < input.length() && input.charAt(cursor) == '|') {
                        cursor++;
                    }
                    return Token.OU;
                }
                case '&' -> {
                    if (cursor < input.length() && input.charAt(cursor) == '&') {
                        cursor++;
                    }
                    return Token.E;
                }
                case '<' -> {
                    if (cursor < input.length() && input.charAt(cursor) == '=') {
                        cursor++;
                        return Token.MENOR_IGUAL;
                    }
                    return Token.MENOR;
                }
                case '>' -> {
                    if (cursor < input.length() && input.charAt(cursor) == '=') {
                        cursor++;
                        return Token.MAIOR_IGUAL;
                    }
                    return Token.MAIOR;
                }
                case '=' -> {
                    return Token.IGUAL;
                }
                case '!' -> {
                    return Token.DIFERENTE;
                }
                case '"' -> {
                    return consumeString();
                }
                default -> {
                    if (Character.isDigit(chr)) {
                        return consumeNumber(chr);
                    } else if (Character.isLetter(chr) || chr == '_') {
                        return consumeIdentifier(chr);
                    } else {
                        throw new ErroLexico.CaractereInvalido(String.valueOf(chr));
                    }
                }
            }
        }
        return null;
    }

    public List<Token> tokens() throws ErroLexico {
        List<Token> tokens = new ArrayList<>();
        Token token;
        while ((token = proximoToken()) != null) {
            tokens.add(token);
        }
        return tokens;
    }

    private Token consumeNumber(char primeiro) throws ErroLexico {
        StringBuilder numero = new StringBuilder().append(primeiro);
        boolean hasDot = false;

        while (cursor < input.length()) {
            char peeked = input.charAt(cursor);

            if (Character.isDigit(peeked) || peeked == '.') {
                if (peeked == '.' && hasDot) {
                    throw new ErroLexico.MultiplosPontos("Numero inválido " + numero + peeked);
                } else if (peeked == '.') {
                    hasDot = true;
                }
                numero.append(peeked);
                cursor++;
            } else {
                break;
            }
        }

        try {
            double valor = Double.parseDouble(numero.toString());
            if (cursor < input.length() && input.charAt(cursor) == '%') {
                cursor++;
                valor = valor / 100.0;
            }
            return Token.numero(valor);
        } catch (NumberFormatException e) {
            throw new ErroLexico.NumeroInvalido(e.getMessage());
        }
    }

    private Token consumeIdentifier(char primeiro) {
        StringBuilder identifier = new StringBuilder().append(primeiro);

        while (cursor < input.length()) {
            char peeked = input.charAt(cursor);
            if (Character.isLetterOrDigit(peeked) || peeked == '_') {
                identifier.append(peeked);
                cursor++;
            } else {
                break;
            }
        }

        String texto = identifier.toString();
        String normalizado = texto.toLowerCase(java.util.Locale.ROOT);
        return switch (normalizado) {
            case "e", "and" -> Token.E;
            case "ou", "or" -> Token.OU;
            case "nao", "não", "not" -> Token.NAO;
            case "definir" -> Token.DEFINIR;
            case "retornar" -> Token.RETORNAR;
            case "entao", "então" -> Token.ENTAO;
            case "senao", "senão" -> Token.SENAO;
            case "caso" -> Token.CASO;
            case "quando" -> Token.QUANDO;
            case "fim", "fim_se", "fim_caso" -> Token.FIM;
            default -> Token.identificador(texto);
        };
    }

    private Token consumeString() throws ErroLexico {
        StringBuilder sb = new StringBuilder();
        while (cursor < input.length()) {
            char c = input.charAt(cursor++);
            if (c == '"') {
                return Token.texto(sb.toString());
            }
            if (c == '\n' || c == '\r') {
                throw new ErroLexico.TextoNaoFechado();
            }
            if (c == '\\') {
                if (cursor >= input.length()) {
                    throw new ErroLexico.TextoNaoFechado();
                }
                char prox = input.charAt(cursor++);
                if (prox == '"' || prox == '\\') {
                    sb.append(prox);
                } else {
                    throw new ErroLexico.CaractereInvalido("\\" + prox);
                }
            } else {
                sb.append(c);
            }
        }
        throw new ErroLexico.TextoNaoFechado();
    }
}
