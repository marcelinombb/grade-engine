package com.gradeengine.formula.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SpringDataFormulaExecutionRepository extends JpaRepository<FormulaExecutionEntity, String> {

    List<FormulaExecutionEntity> findByFormulaCodeIgnoreCase(String formulaCode);
}
