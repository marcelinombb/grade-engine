package com.gradeengine.formula.infrastructure.persistence;

import com.gradeengine.formula.domain.FormulaTestCase;

import java.util.List;
import java.util.Optional;

/**
 * Contrato de persistência para casos de teste do Test Harness ({@link FormulaTestCase}).
 */
public interface FormulaTestCaseRepository {

    FormulaTestCase salvar(FormulaTestCase teste);

    Optional<FormulaTestCase> buscarPorId(String id);

    List<FormulaTestCase> listarPorVersao(String versionId);

    boolean deletar(String id);

    void limpar();
}
