package com.gradeengine.formula.infrastructure.persistence.jpa;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "formulas")
public class FormulaEntity {

    @Id
    @Column(length = 120)
    private String code;

    @Column(nullable = false, length = 64)
    private String id;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(length = 2000)
    private String description;

    @Column(length = 100)
    private String category;

    @Column(length = 64)
    private String createdAt;

    public FormulaEntity() {}

    public FormulaEntity(String id, String code, String name, String description, String category, String createdAt) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.description = description;
        this.category = category;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public String getCategory() { return category; }
    public String getCreatedAt() { return createdAt; }
}
