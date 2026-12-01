package com.gradeengine.engine.functions;

import com.gradeengine.engine.ast.Expr;
import com.gradeengine.engine.interpreter.AvaliadorDecimal;
import com.gradeengine.engine.interpreter.ContextoDeCalculo;
import com.gradeengine.engine.interpreter.ErroDeCalculo;
import com.gradeengine.engine.interpreter.PassoDeCalculo;
import com.gradeengine.engine.parser.ErroDeParse;

import java.math.BigDecimal;
import java.util.List;

/**
 * Contrato para definição de funções matemáticas e lógicas suportadas pelo motor.
 */
public interface Funcao {

    /**
     * Nome canônico em minúsculas (ex: "media", "se", "min", "max", "se_vazio", "arred").
     */
    String nome();

    /**
     * Nomes alternativos ou aliases aceitos (ex: "if" para "se", "maior" para "max").
     */
    default List<String> aliases() {
        return List.of();
    }

    /**
     * Quantidade mínima de argumentos esperada.
     */
    int aridadeMinima();

    /**
     * Quantidade máxima de argumentos permitida (padrão ilimitado).
     */
    default int aridadeMaxima() {
        return Integer.MAX_VALUE;
    }

    /**
     * Descrição funcional para metadados e documentação do Formula Studio.
     */
    default String descricao() {
        return "";
    }

    /**
     * Validação sintática e semântica realizada durante o parse.
     */
    default void validarParse(List<Expr> args) throws ErroDeParse {
        if (args.size() < aridadeMinima()) {
            throw new ErroDeParse.QuantidadeDeArgumentosInvalida(
                args.size() + " argumentos encontrados, onde no mínimo " + aridadeMinima()
                    + " eram esperados para " + nome() + "(...)."
            );
        }
        if (args.size() > aridadeMaxima()) {
            throw new ErroDeParse.QuantidadeDeArgumentosInvalida(
                args.size() + " argumentos encontrados, mas no máximo " + aridadeMaxima()
                    + " eram esperados para " + nome() + "(...)."
            );
        }
    }

    @FunctionalInterface
    interface StepDecimal {
        BigDecimal avaliar(Expr expr) throws ErroDeCalculo;
    }

    @FunctionalInterface
    interface StepDouble {
        double avaliar(Expr expr) throws ErroDeCalculo;
    }

    /**
     * Execução com aritmética decimal exata (BigDecimal).
     */
    BigDecimal avaliarDecimal(List<Expr> args, ContextoDeCalculo contexto, StepDecimal step) throws ErroDeCalculo;

    /**
     * Execução decimal com registro polimórfico opcional no Memorial de Cálculo (OCP).
     */
    default BigDecimal avaliarDecimalComTrilha(
        Expr.Funcao chamada,
        ContextoDeCalculo contexto,
        StepDecimal step,
        List<PassoDeCalculo> passos
    ) throws ErroDeCalculo {
        BigDecimal resultado = avaliarDecimal(chamada.args(), contexto, step);
        if (passos != null) {
            passos.add(new PassoDeCalculo(
                AvaliadorDecimal.formatarExpr(chamada),
                AvaliadorDecimal.formatarNumero(resultado),
                "FUNCAO"
            ));
        }
        return resultado;
    }

    /**
     * Execução com tipo primitivo double (mantido para retrocompatibilidade).
     */
    double avaliarDouble(List<Expr> args, ContextoDeCalculo contexto, StepDouble step) throws ErroDeCalculo;
}
