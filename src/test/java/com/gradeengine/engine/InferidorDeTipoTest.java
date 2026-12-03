package com.gradeengine.engine;

import com.gradeengine.engine.ast.Expr;
import com.gradeengine.engine.lexer.Lexer;
import com.gradeengine.engine.parser.ErroDeParse;
import com.gradeengine.engine.parser.Parser;
import com.gradeengine.engine.validator.InferidorDeTipo;
import com.gradeengine.engine.validator.TipoValor;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class InferidorDeTipoTest {

    private Expr parsear(String formula) throws Exception {
        return new Parser(new Lexer(formula).tokens()).parse();
    }

    @Test
    void deveInferirTipoNumericoParaFormulaAritmeticaECondicional() throws Exception {
        assertEquals(TipoValor.NUMERIC, InferidorDeTipo.inferir(parsear("MEDIA(N1, N2)")));
        assertEquals(TipoValor.NUMERIC, InferidorDeTipo.inferir(parsear(
            "DEFINIR m = MEDIA(N1, N2)\nSE m >= 6 ENTAO RETORNAR m SENAO RETORNAR 0 FIM"
        )));
    }

    @Test
    void deveInferirTipoTextualParaFormulaDeSituacaoComDefinir() throws Exception {
        String formula = """
            DEFINIR media = MEDIA(N1, N2)
            SE FREQ < 75 ENTAO
              RETORNAR "REPROVADO_FALTA"
            SENAO SE media >= 7 ENTAO
              RETORNAR "APROVADO"
            SENAO SE media >= 4 ENTAO
              RETORNAR "EXAME"
            SENAO
              RETORNAR "REPROVADO_NOTA"
            FIM
            """;
        Expr ast = parsear(formula);
        assertEquals(TipoValor.TEXT, InferidorDeTipo.inferir(ast));

        Set<String> literais = InferidorDeTipo.coletarLiteraisTexto(ast);
        assertEquals(Set.of("REPROVADO_FALTA", "APROVADO", "EXAME", "REPROVADO_NOTA"), literais);
    }

    @Test
    void deveRejeitarMisturaDeTiposNosRamosDeSe() throws Exception {
        Expr ast = parsear("SE N1 >= 6 ENTAO RETORNAR \"APROVADO\" SENAO RETORNAR 0 FIM");
        ErroDeParse.TipoInvalido erro = assertThrows(
            ErroDeParse.TipoInvalido.class,
            () -> InferidorDeTipo.inferir(ast)
        );
        assertEquals(
            "Os ramos de SE devem retornar o mesmo tipo (não é permitido misturar texto e número)",
            erro.getMessage()
        );
    }

    @Test
    void deveRejeitarTextoEmOperacaoAritmetica() throws Exception {
        Expr ast = parsear("\"APROVADO\" + 1");
        ErroDeParse.TipoInvalido erro = assertThrows(
            ErroDeParse.TipoInvalido.class,
            () -> InferidorDeTipo.inferir(ast)
        );
        assertEquals("Operação aritmética exige valores numéricos", erro.getMessage());
    }

    @Test
    void deveRejeitarTextoEmDeclaracaoDefinir() throws Exception {
        Expr ast = parsear("DEFINIR x = \"APROVADO\"\nRETORNAR 1");
        ErroDeParse.TipoInvalido erro = assertThrows(
            ErroDeParse.TipoInvalido.class,
            () -> InferidorDeTipo.inferir(ast)
        );
        assertEquals("Declaração 'DEFINIR x' exige valor numérico", erro.getMessage());
    }

    @Test
    void deveRejeitarTextoEmArgumentoDeFuncao() throws Exception {
        Expr ast = parsear("MEDIA(\"APROVADO\", 7)");
        ErroDeParse.TipoInvalido erro = assertThrows(
            ErroDeParse.TipoInvalido.class,
            () -> InferidorDeTipo.inferir(ast)
        );
        assertEquals("A função 'media' exige argumentos numéricos", erro.getMessage());
    }

    @Test
    void deveRejeitarTextoComoOperandoDeComparacao() throws Exception {
        for (String op : new String[]{">", "<", ">=", "<=", "=", "!"}) {
            Expr ast = parsear("SE N1 " + op + " \"APROVADO\" ENTAO \"A\" SENAO \"B\" FIM");
            ErroDeParse.TipoInvalido erro = assertThrows(
                ErroDeParse.TipoInvalido.class,
                () -> InferidorDeTipo.inferir(ast)
            );
            assertEquals("Comparação exige valores numéricos", erro.getMessage());
        }
    }

    @Test
    void deveColetarTodosOsLiteraisEmBlocosAninhados() throws Exception {
        String formula = """
            SE FREQ < 75 ENTAO
              RETORNAR "REPROVADO_FALTA"
            SENAO
              DEFINIR m = MEDIA(N1, N2)
              SE m >= 6 ENTAO
                RETORNAR "APROVADO"
              SENAO
                RETORNAR "REPROVADO_NOTA"
              FIM
            FIM
            """;
        Set<String> literais = InferidorDeTipo.coletarLiteraisTexto(parsear(formula));
        assertEquals(3, literais.size());
        assertTrue(literais.contains("REPROVADO_FALTA"));
        assertTrue(literais.contains("APROVADO"));
        assertTrue(literais.contains("REPROVADO_NOTA"));
    }

    @Test
    void deveInferirTipoEColetarLiteraisEmCasoQuando() throws Exception {
        String numerico = """
            CASO
              QUANDO N1 >= 8 ENTAO 10
              QUANDO N1 >= 6 ENTAO N1
              SENAO 0
            FIM
            """;
        assertEquals(TipoValor.NUMERIC, InferidorDeTipo.inferir(parsear(numerico)));

        String categorico = """
            CASO
              QUANDO FREQ < 75 ENTAO "SR"
              QUANDO MEDIA_FINAL >= 9 ENTAO "SS"
              QUANDO MEDIA_FINAL >= 7 ENTAO "MS"
              SENAO "II"
            FIM
            """;
        Expr astCat = parsear(categorico);
        assertEquals(TipoValor.TEXT, InferidorDeTipo.inferir(astCat));
        assertEquals(Set.of("SR", "SS", "MS", "II"), InferidorDeTipo.coletarLiteraisTexto(astCat));

        Expr misto = parsear("""
            CASO
              QUANDO N1 >= 8 ENTAO "SS"
              QUANDO N1 >= 6 ENTAO 7
              SENAO "II"
            FIM
            """);
        ErroDeParse.TipoInvalido erro = assertThrows(
            ErroDeParse.TipoInvalido.class,
            () -> InferidorDeTipo.inferir(misto)
        );
        assertEquals(
            "Os ramos de CASO devem retornar o mesmo tipo (não é permitido misturar texto e número)",
            erro.getMessage()
        );
    }
}
