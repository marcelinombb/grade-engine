package com.gradeengine.formula.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SpringDataFormulaRepository extends JpaRepository<FormulaEntity, String> {
}
