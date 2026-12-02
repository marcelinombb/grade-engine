package com.gradeengine.formula.domain;

import com.gradeengine.engine.interpreter.PoliticaArredondamento;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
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
    String publishedBy,
    TipoSaida outputType,
    List<String> allowedOutputs
) {
    public FormulaVersion(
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
        this(
            id, formulaCode, version, expression, inputsSchema, roundingPolicy,
            status, createdAt, publishedAt, publishedBy, TipoSaida.NUMERIC, List.of()
        );
    }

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
        if (outputType == null) {
            outputType = TipoSaida.NUMERIC;
        }
        if (allowedOutputs == null) {
            allowedOutputs = List.of();
        } else {
            allowedOutputs = allowedOutputs.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .toList();
        }
    }

    public static FormulaVersion criarRascunho(
        String formulaCode,
        String version,
        String expression,
        Map<String, DefinicaoInput> inputsSchema,
        PoliticaArredondamento roundingPolicy
    ) {
        return criarRascunho(formulaCode, version, expression, inputsSchema, roundingPolicy, TipoSaida.NUMERIC, List.of());
    }

    public static FormulaVersion criarRascunho(
        String formulaCode,
        String version,
        String expression,
        Map<String, DefinicaoInput> inputsSchema,
        PoliticaArredondamento roundingPolicy,
        TipoSaida outputType,
        List<String> allowedOutputs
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
            null,
            outputType,
            allowedOutputs
        );
    }

    public FormulaVersion atualizar(
        String novaExpressao,
        Map<String, DefinicaoInput> novoSchema,
        PoliticaArredondamento novaPolitica
    ) {
        return atualizar(novaExpressao, novoSchema, novaPolitica, null, null);
    }

    public FormulaVersion atualizar(
        String novaExpressao,
        Map<String, DefinicaoInput> novoSchema,
        PoliticaArredondamento novaPolitica,
        TipoSaida novoOutputType,
        List<String> novoAllowedOutputs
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
            null,
            novoOutputType != null ? novoOutputType : this.outputType,
            novoAllowedOutputs != null ? novoAllowedOutputs : this.allowedOutputs
        );
    }

    public FormulaVersion marcarEmTeste() {
        if (status.isImutavel()) {
            throw new IllegalStateException("Não é permitido alterar status de versão publicada");
        }
        return new FormulaVersion(
            id, formulaCode, version, expression, inputsSchema, roundingPolicy,
            StatusVersao.IN_TESTING, createdAt, null, null, outputType, allowedOutputs
        );
    }

    public FormulaVersion publicar(String autor) {
        if (status == StatusVersao.PUBLISHED) {
            return this;
        }
        return new FormulaVersion(
            id, formulaCode, version, expression, inputsSchema, roundingPolicy,
            StatusVersao.PUBLISHED, createdAt, Instant.now().toString(), autor, outputType, allowedOutputs
        );
    }

    public FormulaVersion deprecar() {
        return new FormulaVersion(
            id, formulaCode, version, expression, inputsSchema, roundingPolicy,
            StatusVersao.DEPRECATED, createdAt, publishedAt, publishedBy, outputType, allowedOutputs
        );
    }
}
