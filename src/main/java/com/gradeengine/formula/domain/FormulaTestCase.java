package com.gradeengine.formula.domain;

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
    String expectedText,
    Boolean lastRunPassed,
    String lastRunAt
) {
    public FormulaTestCase(
        String id,
        String versionId,
        String description,
        Map<String, BigDecimal> inputs,
        BigDecimal expectedOutput,
        Boolean lastRunPassed,
        String lastRunAt
    ) {
        this(id, versionId, description, inputs, expectedOutput, null, lastRunPassed, lastRunAt);
    }

    public FormulaTestCase {
        Objects.requireNonNull(versionId, "versionId não pode ser nulo");
        Objects.requireNonNull(description, "description não pode ser nula");
        boolean temDecimal = expectedOutput != null;
        boolean temTexto = expectedText != null;
        if (temDecimal == temTexto) {
            throw new IllegalArgumentException("Caso de teste deve informar exatamente um entre expectedOutput e expectedText");
        }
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
            null,
            null
        );
    }

    public static FormulaTestCase criarCategorico(
        String versionId,
        String description,
        Map<String, BigDecimal> inputs,
        String expectedText
    ) {
        return new FormulaTestCase(
            UUID.randomUUID().toString(),
            versionId,
            description,
            inputs,
            null,
            expectedText,
            null,
            null
        );
    }

    public boolean isCategorico() {
        return expectedText != null;
    }

    public FormulaTestCase comResultado(boolean passou) {
        return new FormulaTestCase(
            id,
            versionId,
            description,
            inputs,
            expectedOutput,
            expectedText,
            passou,
            Instant.now().toString()
        );
    }
}
