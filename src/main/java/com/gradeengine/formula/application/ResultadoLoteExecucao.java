package com.gradeengine.formula.application;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public record ResultadoLoteExecucao(
    String formulaCode,
    String versionUsed,
    int totalProcessado,
    int sucessos,
    int falhas,
    List<ItemSaidaLote> itens
) {
    public record ItemEntradaLote(
        String contextReference,
        Map<String, BigDecimal> inputs
    ) {}

    public record ItemSaidaLote(
        String contextReference,
        boolean sucesso,
        BigDecimal resultado,
        String executionId,
        String erro
    ) {}
}
