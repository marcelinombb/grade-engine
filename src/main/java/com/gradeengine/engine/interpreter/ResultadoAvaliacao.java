package com.gradeengine.engine.interpreter;

import java.util.List;

/**
 * Resultado de uma avaliação tipada ({@link ValorFormula}) acompanhada da trilha explicativa.
 */
public record ResultadoAvaliacao(
    ValorFormula valor,
    List<PassoDeCalculo> passos
) {
}
