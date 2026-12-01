package com.gradeengine.formula.infrastructure.persistence;

import com.gradeengine.formula.domain.FormulaExecution;

import java.util.List;
import java.util.Optional;

/**
 * Contrato de persistência para auditoria de execuções oficiais ({@link FormulaExecution}).
 */
public interface FormulaExecutionRepository {

    FormulaExecution salvar(FormulaExecution execucao);

    Optional<FormulaExecution> buscarPorId(String id);

    List<FormulaExecution> listarPorFormula(String formulaCode);

    void limpar();
}
