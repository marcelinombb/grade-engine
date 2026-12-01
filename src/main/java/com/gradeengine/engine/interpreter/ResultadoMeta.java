package com.gradeengine.engine.interpreter;

import java.math.BigDecimal;

/**
 * Resultado da análise reversa "Quanto falta para passar?" (What-If / Meta).
 */
public record ResultadoMeta(
    boolean alcancavel,
    boolean jaAtingida,
    BigDecimal notaNecessaria,
    BigDecimal notaComMinimo,
    BigDecimal notaComMaximo,
    String mensagem
) {
}
