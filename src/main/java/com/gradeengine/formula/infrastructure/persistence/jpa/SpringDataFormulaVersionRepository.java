package com.gradeengine.formula.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SpringDataFormulaVersionRepository extends JpaRepository<FormulaVersionEntity, String> {

    Optional<FormulaVersionEntity> findByFormulaCodeIgnoreCaseAndVersion(String formulaCode, String version);

    List<FormulaVersionEntity> findByFormulaCodeIgnoreCase(String formulaCode);

    List<FormulaVersionEntity> findByFormulaCodeIgnoreCaseAndStatus(String formulaCode, String status);
}
