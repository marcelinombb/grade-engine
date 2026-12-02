package com.gradeengine.formula.infrastructure.persistence.jpa;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gradeengine.formula.domain.FormulaTestCase;
import com.gradeengine.formula.infrastructure.persistence.FormulaTestCaseRepository;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class JpaFormulaTestCaseRepositoryAdapter implements FormulaTestCaseRepository {

    private static final TypeReference<Map<String, BigDecimal>> INPUTS_TYPE = new TypeReference<>() {};

    private final SpringDataFormulaTestCaseRepository jpa;
    private final ObjectMapper objectMapper;

    public JpaFormulaTestCaseRepositoryAdapter(SpringDataFormulaTestCaseRepository jpa, ObjectMapper objectMapper) {
        this.jpa = jpa;
        this.objectMapper = objectMapper;
    }

    @Override
    public FormulaTestCase salvar(FormulaTestCase teste) {
        try {
            String inputsJson = objectMapper.writeValueAsString(teste.inputs());
            FormulaTestCaseEntity entity = new FormulaTestCaseEntity(
                teste.id(), teste.versionId(), teste.description(), inputsJson,
                teste.expectedOutput(), teste.expectedText(), teste.lastRunPassed(), teste.lastRunAt()
            );
            return toDomain(jpa.save(entity));
        } catch (Exception e) {
            throw new IllegalStateException("Erro ao serializar caso de teste", e);
        }
    }

    @Override
    public Optional<FormulaTestCase> buscarPorId(String id) {
        return jpa.findById(id).map(this::toDomain);
    }

    @Override
    public List<FormulaTestCase> listarPorVersao(String versionId) {
        return jpa.findByVersionId(versionId).stream().map(this::toDomain).toList();
    }

    @Override
    public boolean deletar(String id) {
        if (!jpa.existsById(id)) return false;
        jpa.deleteById(id);
        return true;
    }

    @Override
    public void limpar() {
        jpa.deleteAll();
    }

    private FormulaTestCase toDomain(FormulaTestCaseEntity e) {
        try {
            Map<String, BigDecimal> inputs = (e.getInputsJson() != null && !e.getInputsJson().isBlank())
                ? objectMapper.readValue(e.getInputsJson(), INPUTS_TYPE)
                : Collections.emptyMap();
            return new FormulaTestCase(
                e.getId(), e.getVersionId(), e.getDescription(), inputs,
                e.getExpectedOutput(), e.getExpectedText(), e.getLastRunPassed(), e.getLastRunAt()
            );
        } catch (Exception ex) {
            throw new IllegalStateException("Erro ao desserializar caso de teste", ex);
        }
    }
}
