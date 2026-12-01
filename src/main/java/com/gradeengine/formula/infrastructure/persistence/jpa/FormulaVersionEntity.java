package com.gradeengine.formula.infrastructure.persistence.jpa;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

@Entity
@Table(name = "formula_versions")
public class FormulaVersionEntity {

    @Id
    @Column(length = 64)
    private String id;

    @Column(nullable = false, length = 120)
    private String formulaCode;

    @Column(nullable = false, length = 40)
    private String version;

    @Lob
    @Column(nullable = false)
    private String expression;

    @Lob
    private String inputsSchemaJson;

    @Column(nullable = false)
    private int roundingPrecision;

    @Column(nullable = false, length = 32)
    private String roundingMode;

    @Column(nullable = false, length = 32)
    private String status;

    @Column(length = 64)
    private String createdAt;

    @Column(length = 64)
    private String publishedAt;

    @Column(length = 120)
    private String publishedBy;

    public FormulaVersionEntity() {}

    public FormulaVersionEntity(
        String id, String formulaCode, String version, String expression,
        String inputsSchemaJson, int roundingPrecision, String roundingMode,
        String status, String createdAt, String publishedAt, String publishedBy
    ) {
        this.id = id;
        this.formulaCode = formulaCode;
        this.version = version;
        this.expression = expression;
        this.inputsSchemaJson = inputsSchemaJson;
        this.roundingPrecision = roundingPrecision;
        this.roundingMode = roundingMode;
        this.status = status;
        this.createdAt = createdAt;
        this.publishedAt = publishedAt;
        this.publishedBy = publishedBy;
    }

    public String getId() { return id; }
    public String getFormulaCode() { return formulaCode; }
    public String getVersion() { return version; }
    public String getExpression() { return expression; }
    public String getInputsSchemaJson() { return inputsSchemaJson; }
    public int getRoundingPrecision() { return roundingPrecision; }
    public String getRoundingMode() { return roundingMode; }
    public String getStatus() { return status; }
    public String getCreatedAt() { return createdAt; }
    public String getPublishedAt() { return publishedAt; }
    public String getPublishedBy() { return publishedBy; }
}
