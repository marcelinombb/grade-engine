package com.gradeengine.formula.infrastructure.persistence;

import com.gradeengine.formula.domain.FormulaVersion;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Contrato de persistência para versões governadas ({@link FormulaVersion}).
 */
public interface FormulaVersionRepository {

    FormulaVersion salvar(FormulaVersion versao);

    Optional<FormulaVersion> buscarPorId(String id);

    Optional<FormulaVersion> buscarPorFormulaEVersao(String formulaCode, String version);

    Optional<FormulaVersion> buscarUltimaPublicada(String formulaCode);

    List<FormulaVersion> listarPorFormula(String formulaCode);

    Collection<FormulaVersion> listarTodas();

    void limpar();
}
