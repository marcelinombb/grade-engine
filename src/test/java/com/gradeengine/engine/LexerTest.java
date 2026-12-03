package com.gradeengine.engine;

import com.gradeengine.engine.lexer.ErroLexico;
import com.gradeengine.engine.lexer.Lexer;
import com.gradeengine.engine.lexer.Token;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class LexerTest {

    @Test
    void deveRetornarEmptyQuandoSoTemEspaco() throws ErroLexico {
        Lexer lexer = new Lexer(" ");
        assertEquals(Optional.empty(), lexer.nextToken());
    }

    @Test
    void deveRetornarTokenP1() throws ErroLexico {
        Lexer lexer = new Lexer("P1 + 7.5");
        assertEquals(Optional.of(Token.identificador("P1")), lexer.nextToken());
    }

    @Test
    void deveRetornarTokenPlus() throws ErroLexico {
        Lexer lexer = new Lexer("P1 + 7.5");
        lexer.nextToken();
        assertEquals(Optional.of(Token.PLUS), lexer.nextToken());
    }

    @Test
    void deveRetornarTokenNumber() throws ErroLexico {
        Lexer lexer = new Lexer("P1 + 7.5");
        lexer.nextToken();
        lexer.nextToken();
        assertEquals(Optional.of(Token.numero(7.5)), lexer.nextToken());
    }

    @Test
    void deveRetornarErroCaractereInvalido() {
        Lexer lexer = new Lexer("@");
        assertThrows(ErroLexico.CaractereInvalido.class, lexer::nextToken);
    }

    @Test
    void deveRetornarErroMultiplosPontos() {
        Lexer lexer = new Lexer("7.5.3");
        assertThrows(ErroLexico.MultiplosPontos.class, lexer::nextToken);
    }

    @Test
    void deveRetornarTokenNumberComMultiplosDigitos() throws ErroLexico {
        Lexer lexer = new Lexer("12.75");
        assertEquals(Optional.of(Token.numero(12.75)), lexer.nextToken());
    }

    @Test
    void deveIgnorarEspacosIrregularesEntreTokens() throws ErroLexico {
        Lexer lexer = new Lexer("  P1   +  7.5  ");
        assertEquals(Optional.of(Token.identificador("P1")), lexer.nextToken());
        assertEquals(Optional.of(Token.PLUS), lexer.nextToken());
        assertEquals(Optional.of(Token.numero(7.5)), lexer.nextToken());
        assertEquals(Optional.empty(), lexer.nextToken());
    }

    @Test
    void deveRetornarTokenGreater() throws ErroLexico {
        Lexer lexer = new Lexer(">");
        assertEquals(Optional.of(Token.GREATER), lexer.nextToken());
        assertEquals(Optional.empty(), lexer.nextToken());
    }

    @Test
    void deveRetornarTokenLess() throws ErroLexico {
        Lexer lexer = new Lexer("<");
        assertEquals(Optional.of(Token.LESS), lexer.nextToken());
        assertEquals(Optional.empty(), lexer.nextToken());
    }

    @Test
    void deveRetornarTokenGreaterEq() throws ErroLexico {
        Lexer lexer = new Lexer(">=");
        assertEquals(Optional.of(Token.GREATER_EQ), lexer.nextToken());
        assertEquals(Optional.empty(), lexer.nextToken());
    }

    @Test
    void deveRetornarTokenLessEq() throws ErroLexico {
        Lexer lexer = new Lexer("<=");
        assertEquals(Optional.of(Token.LESS_EQ), lexer.nextToken());
        assertEquals(Optional.empty(), lexer.nextToken());
    }

    @Test
    void deveRetornarTokenEqualComUmUnicoCaractere() throws ErroLexico {
        Lexer lexer = new Lexer("=");
        assertEquals(Optional.of(Token.EQUAL), lexer.nextToken());
        assertEquals(Optional.empty(), lexer.nextToken());
    }

    @Test
    void deveRetornarTokenNotEqualComUmUnicoCaractere() throws ErroLexico {
        Lexer lexer = new Lexer("!");
        assertEquals(Optional.of(Token.NOT_EQUAL), lexer.nextToken());
        assertEquals(Optional.empty(), lexer.nextToken());
    }

    @Test
    void deveRetornarTokensDeComparacaoEmUmaExpressaoCompleta() throws ErroLexico {
        Lexer lexer = new Lexer("P1 > P2");
        assertEquals(Optional.of(Token.identificador("P1")), lexer.nextToken());
        assertEquals(Optional.of(Token.GREATER), lexer.nextToken());
        assertEquals(Optional.of(Token.identificador("P2")), lexer.nextToken());
        assertEquals(Optional.empty(), lexer.nextToken());
    }

    @Test
    void deveReconhecerLiteralTextual() throws ErroLexico {
        Lexer lexer = new Lexer("\"APROVADO\"");
        assertEquals(Optional.of(Token.texto("APROVADO")), lexer.nextToken());
        assertEquals(Optional.empty(), lexer.nextToken());
    }

    @Test
    void deveReconhecerLiteralTextualVazioEEscapes() throws ErroLexico {
        Lexer lexerVazio = new Lexer("\"\"");
        assertEquals(Optional.of(Token.texto("")), lexerVazio.nextToken());

        Lexer lexerEscapes = new Lexer("\"STATUS: \\\"OK\\\" \\\\ FINAL\"");
        assertEquals(Optional.of(Token.texto("STATUS: \"OK\" \\ FINAL")), lexerEscapes.nextToken());
    }

    @Test
    void deveReconhecerRetornarComLiteralTextual() throws ErroLexico {
        Lexer lexer = new Lexer("RETORNAR \"REPROVADO_FALTA\"");
        assertEquals(Optional.of(Token.RETORNAR), lexer.nextToken());
        assertEquals(Optional.of(Token.texto("REPROVADO_FALTA")), lexer.nextToken());
        assertEquals(Optional.empty(), lexer.nextToken());
    }

    @Test
    void deveRejeitarLiteralTextualNaoFechado() {
        Lexer lexer = new Lexer("\"APROVADO");
        assertThrows(ErroLexico.TextoNaoFechado.class, lexer::nextToken);

        Lexer lexerQuebra = new Lexer("\"APROVADO\n\"");
        assertThrows(ErroLexico.TextoNaoFechado.class, lexerQuebra::nextToken);

        Lexer lexerEscapeFinal = new Lexer("\"APROVADO\\");
        assertThrows(ErroLexico.TextoNaoFechado.class, lexerEscapeFinal::nextToken);
    }

    @Test
    void deveRejeitarEscapeInvalidoEmLiteralTextual() {
        Lexer lexer = new Lexer("\"APROVADO\\n\"");
        assertThrows(ErroLexico.CaractereInvalido.class, lexer::nextToken);
    }

    @Test
    void deveTokenizarPalavrasChaveCasoQuandoEFimCaso() throws ErroLexico {
        Lexer lexer = new Lexer("CASO QUANDO N1 >= 7 ENTAO 10 SENAO 0 FIM_CASO");
        assertEquals(Optional.of(Token.CASO), lexer.nextToken());
        assertEquals(Optional.of(Token.QUANDO), lexer.nextToken());
        assertEquals(Optional.of(Token.identificador("N1")), lexer.nextToken());
        assertEquals(Optional.of(Token.MAIOR_IGUAL), lexer.nextToken());
        assertEquals(Optional.of(Token.numero(7.0)), lexer.nextToken());
        assertEquals(Optional.of(Token.ENTAO), lexer.nextToken());
        assertEquals(Optional.of(Token.numero(10.0)), lexer.nextToken());
        assertEquals(Optional.of(Token.SENAO), lexer.nextToken());
        assertEquals(Optional.of(Token.numero(0.0)), lexer.nextToken());
        assertEquals(Optional.of(Token.FIM), lexer.nextToken());
        assertEquals(Optional.empty(), lexer.nextToken());
    }
}
