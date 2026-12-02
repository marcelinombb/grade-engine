package com.gradeengine.engine.interpreter;

/**
 * Representa um passo intermediário registrado durante a avaliação determinística
 * de uma fórmula (Passo a Passo / Execution Trace).
 */
public record PassoDeCalculo(
    String expressao,
    String resultado,
    String tipo
) {
}
