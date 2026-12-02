package com.gradeengine.formula.application;

import com.gradeengine.formula.domain.TipoSaida;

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
        TipoSaida resultType,
        String resultText,
        String executionId,
        String erro
    ) {
        public ItemSaidaLote(
            String contextReference,
            boolean sucesso,
            BigDecimal resultado,
            String executionId,
            String erro
        ) {
            this(contextReference, sucesso, resultado, resultado != null ? TipoSaida.NUMERIC : null, null, executionId, erro);
        }
    }
}
