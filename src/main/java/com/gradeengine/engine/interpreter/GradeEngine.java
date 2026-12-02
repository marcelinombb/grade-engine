package com.gradeengine.engine.interpreter;

import com.gradeengine.engine.ast.Expr;
import com.gradeengine.engine.functions.CatalogoDeFuncoes;
import com.gradeengine.engine.lexer.ErroLexico;
import com.gradeengine.engine.lexer.Lexer;
import com.gradeengine.engine.lexer.Token;
import com.gradeengine.engine.parser.ErroDeParse;
import com.gradeengine.engine.parser.Parser;
import com.gradeengine.engine.validator.InferidorDeTipo;
import com.gradeengine.engine.validator.ResultadoValidacao;
import com.gradeengine.engine.validator.TipoValor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fachada pública do motor: recebe o texto de uma fórmula, faz o parse uma
 * única vez (guardando a AST em cache por texto de fórmula) e avalia contra
 * um ContextoDeCalculo ou Map<String, Double>.
 */
public final class GradeEngine {

    private final CatalogoDeFuncoes catalogo;
    private final Map<String, Expr> cache = new ConcurrentHashMap<>();

    public GradeEngine() {
        this(CatalogoDeFuncoes.padrao());
    }

    public GradeEngine(CatalogoDeFuncoes catalogo) {
        this.catalogo = catalogo != null ? catalogo : CatalogoDeFuncoes.padrao();
    }

    public CatalogoDeFuncoes catalogo() {
        return catalogo;
    }

    public double avaliar(String formula, ContextoDeCalculo contexto) throws ErroDoMotor {
        Expr expressao = obterOuParsear(formula);
        exigirTipoNumerico(expressao);

        try {
            return AvaliadorDecimal.avaliar(expressao, contexto, catalogo).doubleValue();
        } catch (ErroDeCalculo erro) {
            throw ErroDoMotor.calculo(erro);
        }
    }

    public double avaliar(String formula, Map<String, Double> notas) throws ErroDoMotor {
        return avaliar(formula, ContextoDeCalculo.de(notas));
    }

    /**
     * Avalia a fórmula utilizando aritmética decimal exata (BigDecimal) e
     * aplicando a política de arredondamento fornecida.
     */
    public BigDecimal avaliarDecimal(String formula, ContextoDeCalculo contexto, PoliticaArredondamento politica) throws ErroDoMotor {
        Expr expressao = obterOuParsear(formula);
        exigirTipoNumerico(expressao);
        try {
            return AvaliadorDecimal.avaliar(expressao, contexto, politica, catalogo);
        } catch (ErroDeCalculo erro) {
            throw ErroDoMotor.calculo(erro);
        }
    }

    /**
     * Avalia a fórmula com aritmética decimal exata e retorna também o passo a passo
     * do cálculo (trilha de decisões e operações).
     */
    public ResultadoSimulacao avaliarDecimalComTrilha(String formula, ContextoDeCalculo contexto, PoliticaArredondamento politica) throws ErroDoMotor {
        Expr expressao = obterOuParsear(formula);
        exigirTipoNumerico(expressao);
        try {
            return AvaliadorDecimal.avaliarComTrilha(expressao, contexto, politica, catalogo);
        } catch (ErroDeCalculo erro) {
            throw ErroDoMotor.calculo(erro);
        }
    }

    /**
     * Avalia a fórmula produzindo resultado tipado ({@link ValorFormula}):
     * {@code ValorDecimal} para fórmulas numéricas ou {@code ValorTexto} para fórmulas categóricas.
     */
    public ValorFormula avaliarValor(String formula, ContextoDeCalculo contexto, PoliticaArredondamento politica) throws ErroDoMotor {
        Expr expressao = obterOuParsear(formula);
        try {
            return AvaliadorFormula.avaliar(expressao, contexto, politica, catalogo);
        } catch (ErroDeCalculo erro) {
            throw ErroDoMotor.calculo(erro);
        }
    }

    public ValorFormula avaliarValor(String formula, ContextoDeCalculo contexto) throws ErroDoMotor {
        return avaliarValor(formula, contexto, PoliticaArredondamento.padrao());
    }

    public ValorFormula avaliarValor(String formula, Map<String, BigDecimal> notas, PoliticaArredondamento politica) throws ErroDoMotor {
        return avaliarValor(formula, ContextoDeCalculo.deDecimais(notas), politica);
    }

    /**
     * Avalia a fórmula produzindo {@link ResultadoAvaliacao} com {@link ValorFormula} e trilha explicativa.
     */
    public ResultadoAvaliacao avaliarValorComTrilha(String formula, ContextoDeCalculo contexto, PoliticaArredondamento politica) throws ErroDoMotor {
        Expr expressao = obterOuParsear(formula);
        try {
            return AvaliadorFormula.avaliarComTrilha(expressao, contexto, politica, catalogo);
        } catch (ErroDeCalculo erro) {
            throw ErroDoMotor.calculo(erro);
        }
    }

    /**
     * Infere o tipo de saída ({@link TipoValor#NUMERIC} ou {@link TipoValor#TEXT}) da fórmula.
     */
    public TipoValor inferirTipo(String formula) throws ErroDoMotor {
        Expr expressao = obterOuParsear(formula);
        try {
            return InferidorDeTipo.inferir(expressao);
        } catch (ErroDeParse.TipoInvalido erro) {
            throw ErroDoMotor.parse(erro);
        }
    }

    /**
     * Avalia a fórmula com aritmética decimal exata utilizando a política de
     * arredondamento padrão escolar (1 casa decimal, HALF_UP).
     */
    public BigDecimal avaliarDecimal(String formula, ContextoDeCalculo contexto) throws ErroDoMotor {
        return avaliarDecimal(formula, contexto, PoliticaArredondamento.padrao());
    }

    /**
     * Avalia a fórmula a partir de um Map de BigDecimal e política explícita.
     */
    public BigDecimal avaliarDecimal(String formula, Map<String, BigDecimal> notas, PoliticaArredondamento politica) throws ErroDoMotor {
        return avaliarDecimal(formula, ContextoDeCalculo.deDecimais(notas), politica);
    }

    /**
     * Avalia a fórmula a partir de um Map de BigDecimal com política padrão.
     */
    public BigDecimal avaliarDecimal(String formula, Map<String, BigDecimal> notas) throws ErroDoMotor {
        return avaliarDecimal(formula, ContextoDeCalculo.deDecimais(notas), PoliticaArredondamento.padrao());
    }

    /**
     * Só faz o parse (útil para validar uma fórmula no momento do cadastro,
     * antes de qualquer avaliação) e já deixa o resultado em cache.
     */
    public String validar(String formula) throws ErroDoMotor {
        return Expr.descrever(obterOuParsear(formula));
    }

    /**
     * Retorna o conjunto de nomes de variáveis referenciadas na fórmula.
     */
    public Set<String> extrairVariaveis(String formula) throws ErroDoMotor {
        return Expr.variaveisReferenciadas(obterOuParsear(formula));
    }

    /**
     * Mesma checagem de validar(...), mas sem exception: o motivo do erro
     * (se houver) vem embutido no retorno, para uso direto em um fluxo de
     * cadastro sem try/catch, incluindo as variáveis detectadas.
     */
    public ResultadoValidacao validarFormula(String formula) {
        try {
            Expr expr = obterOuParsear(formula);
            TipoValor tipoSaida = InferidorDeTipo.inferir(expr);
            return new ResultadoValidacao.Valida(Expr.descrever(expr), Expr.variaveisReferenciadas(expr), tipoSaida);
        } catch (ErroDeParse erro) {
            return new ResultadoValidacao.Invalida(erro.getMessage());
        } catch (ErroDoMotor erro) {
            return new ResultadoValidacao.Invalida(erro.getMessage());
        }
    }

    /**
     * Expõe a AST já parseada (e cacheada) para quem precisa inspecioná-la
     * antes de avaliar -- hoje, só ExpressionBuilder.build(), que valida as
     * variáveis declaradas contra as efetivamente referenciadas na fórmula.
     */
    public Expr parsear(String formula) throws ErroDoMotor {
        return obterOuParsear(formula);
    }

    private Expr obterOuParsear(String formula) throws ErroDoMotor {
        Expr cacheada = cache.get(formula);
        if (cacheada != null) {
            return cacheada;
        }

        List<Token> tokens;
        try {
            tokens = new Lexer(formula).tokens();
        } catch (ErroLexico erro) {
            throw ErroDoMotor.lexico(erro);
        }

        Expr expressao;
        try {
            expressao = new Parser(tokens, catalogo).parse();
            InferidorDeTipo.inferir(expressao);
        } catch (ErroDeParse erro) {
            throw ErroDoMotor.parse(erro);
        }

        cache.put(formula, expressao);
        return expressao;
    }

    private void exigirTipoNumerico(Expr expressao) throws ErroDoMotor {
        try {
            if (InferidorDeTipo.inferir(expressao) != TipoValor.NUMERIC) {
                throw ErroDoMotor.calculo(new ErroDeCalculo.TipoDeSaidaIncompativel());
            }
        } catch (ErroDeParse.TipoInvalido erro) {
            throw ErroDoMotor.parse(erro);
        }
    }

    public int tamanhoCache() {
        return cache.size();
    }
}
