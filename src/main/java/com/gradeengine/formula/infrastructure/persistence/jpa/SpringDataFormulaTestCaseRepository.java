package com.gradeengine.formula.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SpringDataFormulaTestCaseRepository extends JpaRepository<FormulaTestCaseEntity, String> {

    List<FormulaTestCaseEntity> findByVersionId(String versionId);
}
