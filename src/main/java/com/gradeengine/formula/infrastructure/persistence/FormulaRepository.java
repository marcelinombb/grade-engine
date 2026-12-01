package com.gradeengine.formula.infrastructure.persistence;

import com.gradeengine.formula.domain.Formula;

import java.util.Collection;
import java.util.Optional;

/**
 * Contrato de persistência para o agregado {@link Formula}.
 */
public interface FormulaRepository {

    Formula salvar(Formula formula);

    Optional<Formula> buscarPorCodigo(String code);

    Collection<Formula> listarTodas();

    void limpar();
}
