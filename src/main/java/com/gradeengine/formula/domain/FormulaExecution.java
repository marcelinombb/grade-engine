package com.gradeengine.formula.domain;

import com.gradeengine.api.*;
import com.gradeengine.engine.ast.*;
import com.gradeengine.engine.functions.*;
import com.gradeengine.engine.interpreter.*;
import com.gradeengine.engine.io.*;
import com.gradeengine.engine.lexer.*;
import com.gradeengine.engine.parser.*;
import com.gradeengine.engine.validator.*;
import com.gradeengine.formula.application.*;
import com.gradeengine.formula.config.*;
import com.gradeengine.formula.infrastructure.persistence.*;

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
    String executedAt
) {
    public FormulaExecution {
        Objects.requireNonNull(formulaCode, "formulaCode não pode ser nulo");
        Objects.requireNonNull(versionUsed, "versionUsed não pode ser nula");
        Objects.requireNonNull(result, "result não pode ser nulo");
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
            Instant.now().toString()
        );
    }
}
