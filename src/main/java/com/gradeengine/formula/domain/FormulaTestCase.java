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
 * Cenário de teste persistido associado a uma versão da fórmula.
 */
public record FormulaTestCase(
    String id,
    String versionId,
    String description,
    Map<String, BigDecimal> inputs,
    BigDecimal expectedOutput,
    Boolean lastRunPassed,
    String lastRunAt
) {
    public FormulaTestCase {
        Objects.requireNonNull(versionId, "versionId não pode ser nulo");
        Objects.requireNonNull(description, "description não pode ser nula");
        Objects.requireNonNull(expectedOutput, "expectedOutput não pode ser nulo");
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
        if (inputs == null) {
            inputs = Collections.emptyMap();
        } else {
            inputs = Collections.unmodifiableMap(inputs);
        }
    }

    public static FormulaTestCase criar(
        String versionId,
        String description,
        Map<String, BigDecimal> inputs,
        BigDecimal expectedOutput
    ) {
        return new FormulaTestCase(
            UUID.randomUUID().toString(),
            versionId,
            description,
            inputs,
            expectedOutput,
            null,
            null
        );
    }

    public FormulaTestCase comResultado(boolean passou) {
        return new FormulaTestCase(
            id,
            versionId,
            description,
            inputs,
            expectedOutput,
            passou,
            Instant.now().toString()
        );
    }
}
