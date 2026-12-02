package com.gradeengine.formula.infrastructure.persistence.jpa;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gradeengine.engine.interpreter.PoliticaArredondamento;
import com.gradeengine.formula.domain.DefinicaoInput;
import com.gradeengine.formula.domain.FormulaVersion;
import com.gradeengine.formula.domain.StatusVersao;
import com.gradeengine.formula.domain.TipoSaida;
import com.gradeengine.formula.infrastructure.persistence.FormulaVersionRepository;
import org.springframework.stereotype.Repository;

import java.math.RoundingMode;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class JpaFormulaVersionRepositoryAdapter implements FormulaVersionRepository {

    private static final TypeReference<Map<String, DefinicaoInput>> SCHEMA_TYPE = new TypeReference<>() {};
    private static final TypeReference<List<String>> ALLOWED_OUTPUTS_TYPE = new TypeReference<>() {};

    private final SpringDataFormulaVersionRepository jpa;
    private final ObjectMapper objectMapper;

    public JpaFormulaVersionRepositoryAdapter(SpringDataFormulaVersionRepository jpa, ObjectMapper objectMapper) {
        this.jpa = jpa;
        this.objectMapper = objectMapper;
    }

    @Override
    public FormulaVersion salvar(FormulaVersion versao) {
        try {
            String schemaJson = objectMapper.writeValueAsString(versao.inputsSchema());
            String allowedJson = objectMapper.writeValueAsString(versao.allowedOutputs());
            FormulaVersionEntity entity = new FormulaVersionEntity(
                versao.id(),
                versao.formulaCode(),
                versao.version(),
                versao.expression(),
                schemaJson,
                versao.roundingPolicy().precisao(),
                versao.roundingPolicy().modo().name(),
                versao.status().name(),
                versao.createdAt(),
                versao.publishedAt(),
                versao.publishedBy(),
                versao.outputType().name(),
                allowedJson
            );
            return toDomain(jpa.save(entity));
        } catch (Exception e) {
            throw new IllegalStateException("Erro ao serializar versão da fórmula", e);
        }
    }

    @Override
    public Optional<FormulaVersion> buscarPorId(String id) {
        return jpa.findById(id).map(this::toDomain);
    }

    @Override
    public Optional<FormulaVersion> buscarPorFormulaEVersao(String formulaCode, String version) {
        return jpa.findByFormulaCodeIgnoreCaseAndVersion(formulaCode, version).map(this::toDomain);
    }

    @Override
    public Optional<FormulaVersion> buscarUltimaPublicada(String formulaCode) {
        return jpa.findByFormulaCodeIgnoreCaseAndStatus(formulaCode, StatusVersao.PUBLISHED.name())
            .stream()
            .map(this::toDomain)
            .max((v1, v2) -> {
                if (v1.publishedAt() == null || v2.publishedAt() == null) return 0;
                return v1.publishedAt().compareTo(v2.publishedAt());
            });
    }

    @Override
    public List<FormulaVersion> listarPorFormula(String formulaCode) {
        return jpa.findByFormulaCodeIgnoreCase(formulaCode).stream().map(this::toDomain).toList();
    }

    @Override
    public Collection<FormulaVersion> listarTodas() {
        return jpa.findAll().stream().map(this::toDomain).toList();
    }

    @Override
    public void limpar() {
        jpa.deleteAll();
    }

    private FormulaVersion toDomain(FormulaVersionEntity e) {
        try {
            Map<String, DefinicaoInput> schema = (e.getInputsSchemaJson() != null && !e.getInputsSchemaJson().isBlank())
                ? objectMapper.readValue(e.getInputsSchemaJson(), SCHEMA_TYPE)
                : Collections.emptyMap();
            PoliticaArredondamento politica = new PoliticaArredondamento(
                e.getRoundingPrecision(),
                RoundingMode.valueOf(e.getRoundingMode())
            );
            List<String> allowedOutputs = (e.getAllowedOutputsJson() != null && !e.getAllowedOutputsJson().isBlank())
                ? objectMapper.readValue(e.getAllowedOutputsJson(), ALLOWED_OUTPUTS_TYPE)
                : List.of();
            return new FormulaVersion(
                e.getId(),
                e.getFormulaCode(),
                e.getVersion(),
                e.getExpression(),
                schema,
                politica,
                StatusVersao.valueOf(e.getStatus()),
                e.getCreatedAt(),
                e.getPublishedAt(),
                e.getPublishedBy(),
                TipoSaida.fromStringOrDefault(e.getOutputType()),
                allowedOutputs
            );
        } catch (Exception ex) {
            throw new IllegalStateException("Erro ao desserializar versão da fórmula", ex);
        }
    }
}
