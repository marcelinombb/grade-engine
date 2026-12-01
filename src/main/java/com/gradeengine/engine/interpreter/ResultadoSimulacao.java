package com.gradeengine.engine.interpreter;

import java.math.BigDecimal;
import java.util.List;

/**
 * Resultado de uma avaliação com trilha explicativa passo a passo.
 */
public record ResultadoSimulacao(
    BigDecimal resultado,
    List<PassoDeCalculo> passos
) {
}
