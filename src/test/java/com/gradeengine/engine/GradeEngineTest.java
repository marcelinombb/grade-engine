package com.gradeengine.engine;

import com.gradeengine.engine.interpreter.ContextoDeCalculo;
import com.gradeengine.engine.interpreter.ErroDeCalculo;
import com.gradeengine.engine.interpreter.ErroDoMotor;
import com.gradeengine.engine.interpreter.GradeEngine;
import com.gradeengine.engine.interpreter.PoliticaArredondamento;
import com.gradeengine.engine.interpreter.ResultadoAvaliacao;
import com.gradeengine.engine.interpreter.ResultadoSimulacao;
import com.gradeengine.engine.interpreter.ValorFormula;
import com.gradeengine.engine.lexer.ErroLexico;
import com.gradeengine.engine.parser.ErroDeParse;
import com.gradeengine.engine.validator.ResultadoValidacao;
import com.gradeengine.engine.validator.TipoValor;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class GradeEngineTest {

    private static ContextoDeCalculo contextoCom(String codigo, double nota) {
        return new ContextoDeCalculo().adicionar(codigo, nota);
    }

    @Test
    void avaliaFormulaSimples() throws ErroDoMotor {
        GradeEngine engine = new GradeEngine();
        ContextoDeCalculo contexto = contextoCom("P1", 8.0);

        assertEquals(8.0, engine.avaliar("P1", contexto));
    }

    @Test
    void avaliaDiretoComMap() throws ErroDoMotor {
        GradeEngine engine = new GradeEngine();
        double resultado = engine.avaliar("media(P1, P2)", Map.of("P1", 8.0, "P2", 6.0));
        assertEquals(7.0, resultado);
    }

    @Test
    void avaliaFuncaoMedia() throws ErroDoMotor {
        GradeEngine engine = new GradeEngine();
        ContextoDeCalculo contexto = new ContextoDeCalculo();
        contexto.adicionar("P1", 6.0);
        contexto.adicionar("P2", 10.0);

        assertEquals(8.0, engine.avaliar("media(P1, P2)", contexto));
    }

    @Test
    void validarRetornaDescricaoSemPrecisarDeContexto() throws ErroDoMotor {
        GradeEngine engine = new GradeEngine();

        assertEquals("Variável: P1 + Número: 3.0", engine.validar("P1 + 3"));
    }

    @Test
    void erroLexicoPropagaComCausaCorreta() {
        GradeEngine engine = new GradeEngine();
        ContextoDeCalculo contexto = new ContextoDeCalculo();

        ErroDoMotor erro = assertThrows(ErroDoMotor.class, () -> engine.avaliar("@", contexto));
        assertInstanceOf(ErroLexico.CaractereInvalido.class, erro.getCause());
    }

    @Test
    void erroDeParsePropagaComCausaCorreta() {
        GradeEngine engine = new GradeEngine();
        ContextoDeCalculo contexto = new ContextoDeCalculo();

        ErroDoMotor erro = assertThrows(ErroDoMotor.class, () -> engine.avaliar("P1 +", contexto));
        assertInstanceOf(ErroDeParse.ExpressaoInvalida.class, erro.getCause());
    }

    @Test
    void erroDeCalculoPropagaComCausaCorreta() {
        GradeEngine engine = new GradeEngine();
        ContextoDeCalculo contexto = new ContextoDeCalculo();

        ErroDoMotor erro = assertThrows(ErroDoMotor.class, () -> engine.avaliar("P1 / 0", contexto));
        assertInstanceOf(ErroDeCalculo.DivisaoPorZero.class, erro.getCause());
    }

    @Test
    void reutilizaAstEmCacheParaFormulaRepetida() throws ErroDoMotor {
        GradeEngine engine = new GradeEngine();
        String formula = "media(P1, P2)";

        ContextoDeCalculo contextoAluno1 = new ContextoDeCalculo();
        contextoAluno1.adicionar("P1", 5.0);
        contextoAluno1.adicionar("P2", 7.0);

        ContextoDeCalculo contextoAluno2 = new ContextoDeCalculo();
        contextoAluno2.adicionar("P1", 9.0);
        contextoAluno2.adicionar("P2", 9.0);

        engine.avaliar(formula, contextoAluno1);
        assertEquals(1, engine.tamanhoCache());

        engine.avaliar(formula, contextoAluno2);
        assertEquals(1, engine.tamanhoCache(), "reavaliar a mesma fórmula não deve criar nova entrada no cache");
    }

    @Test
    void formulasDiferentesGeramEntradasDeCacheSeparadas() throws ErroDoMotor {
        GradeEngine engine = new GradeEngine();
        ContextoDeCalculo contexto = contextoCom("P1", 5.0);

        engine.avaliar("P1", contexto);
        engine.avaliar("P1 + 1", contexto);

        assertEquals(2, engine.tamanhoCache());
    }

    @Test
    void validarFormulaRetornaValidaSemPrecisarDeTryCatch() {
        GradeEngine engine = new GradeEngine();

        ResultadoValidacao resultado = engine.validarFormula("media(P1, P2)");

        assertTrue(resultado.valida());
        assertInstanceOf(ResultadoValidacao.Valida.class, resultado);
        assertEquals(
            "media(Variável: P1, Variável: P2)",
            ((ResultadoValidacao.Valida) resultado).descricao()
        );
    }

    @Test
    void validarFormulaRetornaInvalidaComMensagemParaErroLexico() {
        GradeEngine engine = new GradeEngine();

        ResultadoValidacao resultado = engine.validarFormula("P1 @ P2");

        assertFalse(resultado.valida());
        assertInstanceOf(ResultadoValidacao.Invalida.class, resultado);
        assertTrue(((ResultadoValidacao.Invalida) resultado).mensagemDeErro().contains("@"));
    }

    @Test
    void validarFormulaRetornaInvalidaComMensagemParaErroDeParse() {
        GradeEngine engine = new GradeEngine();

        ResultadoValidacao resultado = engine.validarFormula("min()");

        assertFalse(resultado.valida());
        assertInstanceOf(ResultadoValidacao.Invalida.class, resultado);
    }

    @Test
    void validarFormulaNaoLancaExceptionParaFormulaInvalida() {
        GradeEngine engine = new GradeEngine();

        assertDoesNotThrow(() -> engine.validarFormula("P1 +"));
    }

    @Test
    void validarFormulaReutilizaCacheDeAvaliacoesAnteriores() throws ErroDoMotor {
        GradeEngine engine = new GradeEngine();
        String formula = "media(P1, P2)";

        ContextoDeCalculo contexto = new ContextoDeCalculo();
        contexto.adicionar("P1", 5.0);
        contexto.adicionar("P2", 7.0);

        engine.avaliar(formula, contexto);
        assertEquals(1, engine.tamanhoCache());

        engine.validarFormula(formula);
        assertEquals(1, engine.tamanhoCache(), "validarFormula não deve reparsear uma fórmula já em cache");
    }

    @Test
    void extrairVariaveisRetornaConjuntoCorreto() throws ErroDoMotor {
        GradeEngine engine = new GradeEngine();
        var vars = engine.extrairVariaveis("SE(MEDIA(N1, N2) >= 6, MEDIA(N1, N2), SE_VAZIO(REC, 0))");
        assertEquals(Set.of("N1", "N2", "REC"), vars);
    }

    @Test
    void validarFormulaIncluiVariaveisDetectadas() {
        GradeEngine engine = new GradeEngine();
        ResultadoValidacao resultado = engine.validarFormula("SE(MEDIA(P1, P2) >= 6, P1, P2)");
        assertTrue(resultado.valida());
        assertInstanceOf(ResultadoValidacao.Valida.class, resultado);
        ResultadoValidacao.Valida valida = (ResultadoValidacao.Valida) resultado;
        assertEquals(Set.of("P1", "P2"), valida.variaveis());
    }

    @Test
    void avaliaDecimalComArredondamentoHalfUp() throws ErroDoMotor {
        GradeEngine engine = new GradeEngine();
        ContextoDeCalculo contexto = new ContextoDeCalculo();
        contexto.adicionar("N1", new BigDecimal("6.1"));
        contexto.adicionar("N2", new BigDecimal("7.2"));

        BigDecimal resultado = engine.avaliarDecimal(
            "MEDIA(N1, N2)",
            contexto,
            new PoliticaArredondamento(1, RoundingMode.HALF_UP)
        );
        assertEquals(new BigDecimal("6.7"), resultado);
    }

    @Test
    void avaliaDecimalComTruncamento() throws ErroDoMotor {
        GradeEngine engine = new GradeEngine();
        ContextoDeCalculo contexto = new ContextoDeCalculo();
        contexto.adicionar("N1", new BigDecimal("6.1"));
        contexto.adicionar("N2", new BigDecimal("7.2"));

        BigDecimal resultado = engine.avaliarDecimal(
            "MEDIA(N1, N2)",
            contexto,
            PoliticaArredondamento.truncamento()
        );
        assertEquals(new BigDecimal("6.6"), resultado);
    }

    @Test
    void avaliaSeVazioTratandoVariavelAusente() throws ErroDoMotor {
        GradeEngine engine = new GradeEngine();
        ContextoDeCalculo contexto = new ContextoDeCalculo();
        contexto.adicionar("N1", 4.0);
        contexto.adicionar("N2", 4.0);
        // REC não fornecida

        BigDecimal resultado = engine.avaliarDecimal(
            "SE(MEDIA(N1, N2) >= 6, MEDIA(N1, N2), SE_VAZIO(REC, 0))",
            contexto
        );
        assertEquals(new BigDecimal("0.0"), resultado);
    }

    @Test
    void avaliaOperadoresLogicosEOuEmCondicional() throws ErroDoMotor {
        GradeEngine engine = new GradeEngine();
        String formula = "SE(MEDIA(N1, N2) >= 6 E FREQ >= 75, MEDIA(N1, N2), 0)";

        ContextoDeCalculo aprovado = new ContextoDeCalculo()
            .adicionar("N1", 7.0).adicionar("N2", 8.0).adicionar("FREQ", 80.0);
        assertEquals(new BigDecimal("7.5"), engine.avaliarDecimal(formula, aprovado));

        ContextoDeCalculo reprovadoFalta = new ContextoDeCalculo()
            .adicionar("N1", 9.0).adicionar("N2", 9.0).adicionar("FREQ", 70.0);
        assertEquals(new BigDecimal("0.0"), engine.avaliarDecimal(formula, reprovadoFalta));

        String formulaOu = "SE(N1 >= 9 OU N2 >= 9, 10, MEDIA(N1, N2))";
        ContextoDeCalculo destaque = new ContextoDeCalculo().adicionar("N1", 5.0).adicionar("N2", 9.5);
        assertEquals(new BigDecimal("10.0"), engine.avaliarDecimal(formulaOu, destaque));
    }

    @Test
    void avaliaFuncoesSomaLimitarEMediaMaiores() throws ErroDoMotor {
        GradeEngine engine = new GradeEngine();
        ContextoDeCalculo ctx = new ContextoDeCalculo()
            .adicionar("P1", 4.0)
            .adicionar("P2", 8.0)
            .adicionar("P3", 9.0)
            .adicionar("BONUS", 3.0);

        assertEquals(new BigDecimal("21.0"), engine.avaliarDecimal("SOMA(P1, P2, P3)", ctx));
        assertEquals(new BigDecimal("10.0"), engine.avaliarDecimal("LIMITAR(P3 + BONUS, 0, 10)", ctx));
        assertEquals(new BigDecimal("0.0"), engine.avaliarDecimal("CLAMP(P1 - 10, 0, 10)", ctx));
        assertEquals(new BigDecimal("8.5"), engine.avaliarDecimal("MEDIA_MAIORES(2, P1, P2, P3)", ctx));
    }

    @Test
    void avaliaSintaxePortugolComDefinirESenaoSe() throws ErroDoMotor {
        GradeEngine engine = new GradeEngine();
        String formula = """
            DEFINIR media_parcial = MEDIA(N1, N2)
            SE media_parcial >= 7 ENTAO
                media_parcial
            SENAO SE media_parcial >= 4 ENTAO
                MEDIA(media_parcial, SE_VAZIO(REC, 0))
            SENAO
                0
            FIM
            """;

        // Variável local media_parcial NÃO deve aparecer como entrada externa obrigatória
        assertEquals(Set.of("N1", "N2", "REC"), engine.extrairVariaveis(formula));

        ContextoDeCalculo aprovado = new ContextoDeCalculo().adicionar("N1", 8.0).adicionar("N2", 7.0);
        assertEquals(new BigDecimal("7.5"), engine.avaliarDecimal(formula, aprovado));

        ContextoDeCalculo recuperacao = new ContextoDeCalculo()
            .adicionar("N1", 4.0).adicionar("N2", 6.0).adicionar("REC", 7.0);
        ResultadoSimulacao sim = engine.avaliarDecimalComTrilha(formula, recuperacao, PoliticaArredondamento.padrao());
        assertEquals(new BigDecimal("6.0"), sim.resultado());
        assertTrue(sim.passos().stream().anyMatch(p -> "VARIAVEL".equals(p.tipo()) && p.expressao().contains("DEFINIR media_parcial")));

        ContextoDeCalculo reprovadoDireto = new ContextoDeCalculo().adicionar("N1", 2.0).adicionar("N2", 3.0);
        assertEquals(new BigDecimal("0.0"), engine.avaliarDecimal(formula, reprovadoDireto));
    }

    @Test
    void avaliaPacoteFacilidadesAcademicas() throws ErroDoMotor {
        GradeEngine engine = new GradeEngine();
        ContextoDeCalculo ctx = new ContextoDeCalculo()
            .adicionar("P1", 7.0)
            .adicionar("P2", 8.0)
            .adicionar("TRAB", 10.0)
            .adicionar("FREQ", 60.0);

        // Comentários // + Porcentagem literal % + Operador NAO
        String formulaPct = """
            // Resolução Consuni 2026
            SE NAO (FREQ >= 75) ENTAO
                0
            SENAO
                P1 * 30% + P2 * 50% + TRAB * 20%
            FIM
            """;
        assertEquals(new BigDecimal("0.0"), engine.avaliarDecimal(formulaPct, ctx));
        ctx.adicionar("FREQ", 85.0);
        assertEquals(new BigDecimal("8.1"), engine.avaliarDecimal(formulaPct, ctx));

        // MEDIA_PONDERADA
        assertEquals(new BigDecimal("8.0"), engine.avaliarDecimal("MEDIA_PONDERADA(P1, 2, P2, 3, TRAB, 1)", ctx));
    }

    @Test
    void avaliaPalavraChaveRetornarEmBlocosERamosCondicionais() throws ErroDoMotor {
        GradeEngine engine = new GradeEngine();
        String formula = """
            // 1. Calcula a nota regular somando o bônus (teto 10)
            DEFINIR media_provas = MEDIA_PONDERADA(P1, 2, P2, 3)
            DEFINIR nota_regular = LIMITAR(media_provas + SE_VAZIO(BONUS, 0), 0, 10)

            // 2. Reprova por falta se presença for menor que 75%
            SE FREQ < 75 ENTAO
              RETORNAR 0
            SENAO SE nota_regular >= 7 ENTAO
              RETORNAR nota_regular
            SENAO SE nota_regular >= 4 ENTAO
              DEFINIR media_pos_exame = MEDIA(nota_regular, SE_VAZIO(EXAME, 0))
              RETORNAR MAIOR(nota_regular, media_pos_exame)
            SENAO
              RETORNAR nota_regular
            FIM
            """;

        assertEquals(Set.of("P1", "P2", "BONUS", "FREQ", "EXAME"), engine.extrairVariaveis(formula));

        // Caso 1: Reprovado por falta
        ContextoDeCalculo falta = new ContextoDeCalculo()
            .adicionar("P1", 8.0).adicionar("P2", 8.0).adicionar("FREQ", 60.0);
        assertEquals(new BigDecimal("0.0"), engine.avaliarDecimal(formula, falta));

        // Caso 2: Aprovado direto com bônus limitado a 10
        ContextoDeCalculo direto = new ContextoDeCalculo()
            .adicionar("P1", 9.0).adicionar("P2", 9.0).adicionar("BONUS", 2.0).adicionar("FREQ", 90.0);
        assertEquals(new BigDecimal("10.0"), engine.avaliarDecimal(formula, direto));

        // Caso 3: Exame final melhora a nota (nota_regular = 5.0, EXAME = 7.0 -> 6.0)
        ContextoDeCalculo exame = new ContextoDeCalculo()
            .adicionar("P1", 5.0).adicionar("P2", 5.0).adicionar("FREQ", 80.0).adicionar("EXAME", 7.0);
        assertEquals(new BigDecimal("6.0"), engine.avaliarDecimal(formula, exame));
    }

    @Test
    void avaliaFormulaCategoricaComCurtoCircuitoEDefinir() throws ErroDoMotor {
        GradeEngine engine = new GradeEngine();
        String formula = """
            // Regra oficial de situação semestral (Frequência mínima 75%)
            DEFINIR media = MEDIA(N1, N2)
            SE FREQ < 75 ENTAO
              RETORNAR "REPROVADO_FALTA"
            SENAO SE media >= 7 ENTAO
              RETORNAR "APROVADO"
            SENAO SE media >= 4 ENTAO
              DEFINIR media_pos = MEDIA(media, SE_VAZIO(EXAME, 0))
              SE media_pos >= 5 ENTAO
                RETORNAR "APROVADO"
              SENAO
                RETORNAR "REPROVADO_NOTA"
              FIM
            SENAO
              RETORNAR "REPROVADO_NOTA"
            FIM
            """;

        assertEquals(TipoValor.TEXT, engine.inferirTipo(formula));
        ResultadoValidacao validacao = engine.validarFormula(formula);
        assertTrue(validacao.valida());
        assertEquals(TipoValor.TEXT, ((ResultadoValidacao.Valida) validacao).tipoSaida());

        // Frequência insuficiente com média alta -> REPROVADO_FALTA
        ContextoDeCalculo faltaComMediaAlta = new ContextoDeCalculo()
            .adicionar("N1", 9.0).adicionar("N2", 9.0).adicionar("FREQ", 60.0);
        ValorFormula resFalta = engine.avaliarValor(formula, faltaComMediaAlta);
        assertTrue(resFalta.isTexto());
        assertEquals("REPROVADO_FALTA", resFalta.comoTexto());

        // Média alta -> APROVADO (sem avaliar ramo de exame)
        ContextoDeCalculo aprovado = new ContextoDeCalculo()
            .adicionar("N1", 8.0).adicionar("N2", 7.5).adicionar("FREQ", 90.0);
        assertEquals("APROVADO", engine.avaliarValor(formula, aprovado).comoTexto());

        // Ramo aninhado com DEFINIR
        ContextoDeCalculo exameAprovado = new ContextoDeCalculo()
            .adicionar("N1", 5.0).adicionar("N2", 5.0).adicionar("FREQ", 80.0).adicionar("EXAME", 6.0);
        ResultadoAvaliacao av = engine.avaliarValorComTrilha(formula, exameAprovado, PoliticaArredondamento.padrao());
        assertEquals("APROVADO", av.valor().comoTexto());
        assertTrue(av.passos().stream().anyMatch(p -> "VARIAVEL".equals(p.tipo())));
        assertTrue(av.passos().stream().anyMatch(p -> "CONDICAO".equals(p.tipo())));
        assertTrue(av.passos().stream().anyMatch(p -> "RETORNO".equals(p.tipo())));
    }

    @Test
    void avaliacaoNumericaDeFormulaCategoricaFalhaComErroDeTipo() {
        GradeEngine engine = new GradeEngine();
        String formula = "SE FREQ < 75 ENTAO RETORNAR \"REPROVADO_FALTA\" SENAO RETORNAR \"APROVADO\" FIM";
        ContextoDeCalculo ctx = new ContextoDeCalculo().adicionar("FREQ", 80.0);

        ErroDoMotor erro = assertThrows(ErroDoMotor.class, () -> engine.avaliarDecimal(formula, ctx));
        assertTrue(erro.getCause() instanceof ErroDeCalculo.TipoDeSaidaIncompativel);
        assertEquals(
            "A fórmula produz saída textual e não pode ser avaliada como valor numérico",
            erro.getMessage()
        );
    }

    @Test
    void politicaDeArredondamentoNaoAlteraResultadoTextualEMantemTrilhaNumerica() throws ErroDoMotor {
        GradeEngine engine = new GradeEngine();
        PoliticaArredondamento pol = new PoliticaArredondamento(2, RoundingMode.DOWN);

        ResultadoAvaliacao texto = engine.avaliarValorComTrilha("RETORNAR \"APROVADO\"", new ContextoDeCalculo(), pol);
        assertEquals("APROVADO", texto.valor().comoTexto());
        assertTrue(texto.passos().stream().noneMatch(p -> "ARREDONDAMENTO".equals(p.tipo())));

        ContextoDeCalculo ctx = new ContextoDeCalculo().adicionar("N1", 6.1).adicionar("N2", 7.2);
        ResultadoSimulacao numSim = engine.avaliarDecimalComTrilha("MEDIA(N1, N2)", ctx, pol);
        ResultadoAvaliacao numAv = engine.avaliarValorComTrilha("MEDIA(N1, N2)", ctx, pol);
        assertEquals(numSim.resultado(), numAv.valor().comoDecimal());
        assertEquals(numSim.passos(), numAv.passos());
    }

    @Test
    void deveAvaliarCasoQuandoNumericoECategoricoComCurtoCircuitoETrilha() throws ErroDoMotor {
        GradeEngine engine = new GradeEngine();

        String formulaMencoes = """
            DEFINIR mf = MEDIA(N1, N2)
            CASO
              QUANDO FREQ < 75 ENTAO RETORNAR "SR"
              QUANDO mf >= 9 ENTAO RETORNAR "SS"
              QUANDO mf >= 7 ENTAO RETORNAR "MS"
              QUANDO mf >= 5 ENTAO RETORNAR "MM"
              SENAO RETORNAR "II"
            FIM
            """;

        ResultadoAvaliacao sr = engine.avaliarValorComTrilha(
            formulaMencoes,
            new ContextoDeCalculo().adicionar("N1", 10.0).adicionar("N2", 10.0).adicionar("FREQ", 60.0),
            PoliticaArredondamento.padrao()
        );
        assertEquals("SR", sr.valor().comoTexto());
        assertTrue(sr.passos().stream().anyMatch(p -> "CONDICAO".equals(p.tipo()) && p.resultado().contains("VERDADEIRO")));
        assertEquals(1, sr.passos().stream().filter(p -> "CONDICAO".equals(p.tipo())).count());

        ResultadoAvaliacao mm = engine.avaliarValorComTrilha(
            formulaMencoes,
            new ContextoDeCalculo().adicionar("N1", 5.0).adicionar("N2", 6.0).adicionar("FREQ", 80.0),
            PoliticaArredondamento.padrao()
        );
        assertEquals("MM", mm.valor().comoTexto());
        assertEquals(4, mm.passos().stream().filter(p -> "CONDICAO".equals(p.tipo())).count());

        // Curto-circuito numérico: o ramo não escolhido contém divisão por zero e variável ausente
        String formulaNumerica = """
            CASO
              QUANDO N1 >= 7 ENTAO N1
              QUANDO N1 >= 4 ENTAO VAR_INEXISTENTE / 0
              SENAO 0
            FIM
            """;
        ResultadoSimulacao sim = engine.avaliarDecimalComTrilha(
            formulaNumerica,
            new ContextoDeCalculo().adicionar("N1", 8.5),
            PoliticaArredondamento.padrao()
        );
        assertEquals(new BigDecimal("8.5"), sim.resultado());
        assertTrue(sim.passos().stream().anyMatch(p -> p.expressao().startsWith("Quando: ")));
    }
}
