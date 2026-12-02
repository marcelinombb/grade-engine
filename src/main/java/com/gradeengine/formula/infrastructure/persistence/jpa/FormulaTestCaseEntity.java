package com.gradeengine.formula.infrastructure.persistence.jpa;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "formula_test_cases")
public class FormulaTestCaseEntity {

    @Id
    @Column(length = 64)
    private String id;

    @Column(nullable = false, length = 64)
    private String versionId;

    @Column(nullable = false, length = 500)
    private String description;

    @Lob
    private String inputsJson;

    @Column(nullable = true, precision = 12, scale = 4)
    private BigDecimal expectedOutput;

    @Column(length = 255)
    private String expectedText;

    private Boolean lastRunPassed;

    @Column(length = 64)
    private String lastRunAt;

    public FormulaTestCaseEntity() {}

    public FormulaTestCaseEntity(
        String id, String versionId, String description, String inputsJson,
        BigDecimal expectedOutput, Boolean lastRunPassed, String lastRunAt
    ) {
        this(id, versionId, description, inputsJson, expectedOutput, null, lastRunPassed, lastRunAt);
    }

    public FormulaTestCaseEntity(
        String id, String versionId, String description, String inputsJson,
        BigDecimal expectedOutput, String expectedText, Boolean lastRunPassed, String lastRunAt
    ) {
        this.id = id;
        this.versionId = versionId;
        this.description = description;
        this.inputsJson = inputsJson;
        this.expectedOutput = expectedOutput;
        this.expectedText = expectedText;
        this.lastRunPassed = lastRunPassed;
        this.lastRunAt = lastRunAt;
    }

    public String getId() { return id; }
    public String getVersionId() { return versionId; }
    public String getDescription() { return description; }
    public String getInputsJson() { return inputsJson; }
    public BigDecimal getExpectedOutput() { return expectedOutput; }
    public String getExpectedText() { return expectedText; }
    public Boolean getLastRunPassed() { return lastRunPassed; }
    public String getLastRunAt() { return lastRunAt; }
}
