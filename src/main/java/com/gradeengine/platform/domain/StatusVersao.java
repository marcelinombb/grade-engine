package com.gradeengine.platform.domain;

/**
 * Ciclo de vida rigoroso de uma versão de fórmula.
 */
public enum StatusVersao {
    DRAFT,
    IN_TESTING,
    PUBLISHED,
    DEPRECATED;

    public boolean isEditavel() {
        return this == DRAFT || this == IN_TESTING;
    }

    public boolean isImutavel() {
        return this == PUBLISHED || this == DEPRECATED;
    }
}
