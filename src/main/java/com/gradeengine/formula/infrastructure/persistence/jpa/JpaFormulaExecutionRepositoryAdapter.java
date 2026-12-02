package com.gradeengine.formula.infrastructure.persistence.jpa;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gradeengine.formula.domain.FormulaExecution;
import com.gradeengine.formula.infrastructure.persistence.FormulaExecutionRepository;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class JpaFormulaExecutionRepositoryAdapter implements FormulaExecutionRepository {

    private static final TypeReference<Map<String, BigDecimal>> INPUTS_TYPE = new TypeReference<>() {};

    private final SpringDataFormulaExecutionRepository jpa;
    private final ObjectMapper objectMapper;

    public JpaFormulaExecutionRepositoryAdapter(SpringDataFormulaExecutionRepository jpa, ObjectMapper objectMapper) {
        this.jpa = jpa;
        this.objectMapper = objectMapper;
    }

    @Override
    public FormulaExecution salvar(FormulaExecution execucao) {
        try {
            String inputsJson = objectMapper.writeValueAsString(execucao.inputsSnapshot());
            FormulaExecutionEntity entity = new FormulaExecutionEntity(
                execucao.id(), execucao.formulaCode(), execucao.versionUsed(),
                execucao.contextReference(), inputsJson, execucao.result(), execucao.resultText(), execucao.executedAt()
            );
            return toDomain(jpa.save(entity));
        } catch (Exception e) {
            throw new IllegalStateException("Erro ao serializar execução", e);
        }
    }

    @Override
    public Optional<FormulaExecution> buscarPorId(String id) {
        return jpa.findById(id).map(this::toDomain);
    }

    @Override
    public List<FormulaExecution> listarPorFormula(String formulaCode) {
        return jpa.findByFormulaCodeIgnoreCase(formulaCode).stream().map(this::toDomain).toList();
    }

    @Override
    public void limpar() {
        jpa.deleteAll();
    }

    private FormulaExecution toDomain(FormulaExecutionEntity e) {
        try {
            Map<String, BigDecimal> inputs = (e.getInputsSnapshotJson() != null && !e.getInputsSnapshotJson().isBlank())
                ? objectMapper.readValue(e.getInputsSnapshotJson(), INPUTS_TYPE)
                : Collections.emptyMap();
            return new FormulaExecution(
                e.getId(), e.getFormulaCode(), e.getVersionUsed(), e.getContextReference(),
                inputs, e.getResult(), e.getResultText(), e.getExecutedAt()
            );
        } catch (Exception ex) {
            throw new IllegalStateException("Erro ao desserializar execução", ex);
        }
    }
}
