package com.gradeengine.formula.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Registro imutável de auditoria de cálculo oficial de nota.
 */
public record FormulaExecution(
    String id,
    String formulaCode,
    String versionUsed,
    String contextReference,
    Map<String, BigDecimal> inputsSnapshot,
    BigDecimal result,
    String resultText,
    String executedAt
) {
    public FormulaExecution(
        String id,
        String formulaCode,
        String versionUsed,
        String contextReference,
        Map<String, BigDecimal> inputsSnapshot,
        BigDecimal result,
        String executedAt
    ) {
        this(id, formulaCode, versionUsed, contextReference, inputsSnapshot, result, null, executedAt);
    }

    public FormulaExecution {
        Objects.requireNonNull(formulaCode, "formulaCode não pode ser nulo");
        Objects.requireNonNull(versionUsed, "versionUsed não pode ser nula");
        boolean temDecimal = result != null;
        boolean temTexto = resultText != null;
        if (temDecimal == temTexto) {
            throw new IllegalArgumentException("Execução deve registrar exatamente um entre result e resultText");
        }
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
        if (inputsSnapshot == null) {
            inputsSnapshot = Collections.emptyMap();
        } else {
            inputsSnapshot = Collections.unmodifiableMap(inputsSnapshot);
        }
        if (executedAt == null) {
            executedAt = Instant.now().toString();
        }
    }

    public static FormulaExecution registrar(
        String formulaCode,
        String versionUsed,
        String contextReference,
        Map<String, BigDecimal> inputsSnapshot,
        BigDecimal result
    ) {
        return new FormulaExecution(
            UUID.randomUUID().toString(),
            formulaCode,
            versionUsed,
            contextReference,
            inputsSnapshot,
            result,
            null,
            Instant.now().toString()
        );
    }

    public static FormulaExecution registrarCategorico(
        String formulaCode,
        String versionUsed,
        String contextReference,
        Map<String, BigDecimal> inputsSnapshot,
        String resultText
    ) {
        return new FormulaExecution(
            UUID.randomUUID().toString(),
            formulaCode,
            versionUsed,
            contextReference,
            inputsSnapshot,
            null,
            resultText,
            Instant.now().toString()
        );
    }

    public TipoSaida resultType() {
        return resultText != null ? TipoSaida.CATEGORICAL : TipoSaida.NUMERIC;
    }
}
