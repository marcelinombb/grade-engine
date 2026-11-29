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


import java.time.Instant;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Representa uma versão específica e governada de uma fórmula.
 */
public record FormulaVersion(
    String id,
    String formulaCode,
    String version,
    String expression,
    Map<String, DefinicaoInput> inputsSchema,
    PoliticaArredondamento roundingPolicy,
    StatusVersao status,
    String createdAt,
    String publishedAt,
    String publishedBy
) {
    public FormulaVersion {
        Objects.requireNonNull(formulaCode, "formulaCode não pode ser nulo");
        Objects.requireNonNull(version, "version não pode ser nula");
        Objects.requireNonNull(expression, "expression não pode ser nula");
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
        if (status == null) {
            status = StatusVersao.DRAFT;
        }
        if (inputsSchema == null) {
            inputsSchema = Collections.emptyMap();
        } else {
            inputsSchema = Collections.unmodifiableMap(inputsSchema);
        }
        if (roundingPolicy == null) {
            roundingPolicy = PoliticaArredondamento.padrao();
        }
        if (createdAt == null) {
            createdAt = Instant.now().toString();
        }
    }

    public static FormulaVersion criarRascunho(
        String formulaCode,
        String version,
        String expression,
        Map<String, DefinicaoInput> inputsSchema,
        PoliticaArredondamento roundingPolicy
    ) {
        return new FormulaVersion(
            UUID.randomUUID().toString(),
            formulaCode,
            version,
            expression,
            inputsSchema,
            roundingPolicy,
            StatusVersao.DRAFT,
            Instant.now().toString(),
            null,
            null
        );
    }

    public FormulaVersion atualizar(
        String novaExpressao,
        Map<String, DefinicaoInput> novoSchema,
        PoliticaArredondamento novaPolitica
    ) {
        if (status.isImutavel()) {
            throw new IllegalStateException("Não é permitido editar uma versão publicada ou depreciada");
        }
        return new FormulaVersion(
            this.id,
            this.formulaCode,
            this.version,
            novaExpressao != null ? novaExpressao : this.expression,
            novoSchema != null ? novoSchema : this.inputsSchema,
            novaPolitica != null ? novaPolitica : this.roundingPolicy,
            StatusVersao.DRAFT,
            this.createdAt,
            null,
            null
        );
    }

    public FormulaVersion marcarEmTeste() {
        if (status.isImutavel()) {
            throw new IllegalStateException("Não é permitido alterar status de versão publicada");
        }
        return new FormulaVersion(
            id, formulaCode, version, expression, inputsSchema, roundingPolicy,
            StatusVersao.IN_TESTING, createdAt, null, null
        );
    }

    public FormulaVersion publicar(String autor) {
        if (status == StatusVersao.PUBLISHED) {
            return this;
        }
        return new FormulaVersion(
            id, formulaCode, version, expression, inputsSchema, roundingPolicy,
            StatusVersao.PUBLISHED, createdAt, Instant.now().toString(), autor
        );
    }

    public FormulaVersion deprecar() {
        return new FormulaVersion(
            id, formulaCode, version, expression, inputsSchema, roundingPolicy,
            StatusVersao.DEPRECATED, createdAt, publishedAt, publishedBy
        );
    }
}
