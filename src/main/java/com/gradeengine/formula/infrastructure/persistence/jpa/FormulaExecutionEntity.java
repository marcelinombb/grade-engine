package com.gradeengine.formula.infrastructure.persistence.jpa;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "formula_executions")
public class FormulaExecutionEntity {

    @Id
    @Column(length = 64)
    private String id;

    @Column(nullable = false, length = 120)
    private String formulaCode;

    @Column(nullable = false, length = 40)
    private String versionUsed;

    @Column(length = 200)
    private String contextReference;

    @Lob
    private String inputsSnapshotJson;

    @Column(nullable = true, precision = 12, scale = 4)
    private BigDecimal result;

    @Column(length = 255)
    private String resultText;

    @Column(length = 64)
    private String executedAt;

    public FormulaExecutionEntity() {}

    public FormulaExecutionEntity(
        String id, String formulaCode, String versionUsed, String contextReference,
        String inputsSnapshotJson, BigDecimal result, String executedAt
    ) {
        this(id, formulaCode, versionUsed, contextReference, inputsSnapshotJson, result, null, executedAt);
    }

    public FormulaExecutionEntity(
        String id, String formulaCode, String versionUsed, String contextReference,
        String inputsSnapshotJson, BigDecimal result, String resultText, String executedAt
    ) {
        this.id = id;
        this.formulaCode = formulaCode;
        this.versionUsed = versionUsed;
        this.contextReference = contextReference;
        this.inputsSnapshotJson = inputsSnapshotJson;
        this.result = result;
        this.resultText = resultText;
        this.executedAt = executedAt;
    }

    public String getId() { return id; }
    public String getFormulaCode() { return formulaCode; }
    public String getVersionUsed() { return versionUsed; }
    public String getContextReference() { return contextReference; }
    public String getInputsSnapshotJson() { return inputsSnapshotJson; }
    public BigDecimal getResult() { return result; }
    public String getResultText() { return resultText; }
    public String getExecutedAt() { return executedAt; }
}
