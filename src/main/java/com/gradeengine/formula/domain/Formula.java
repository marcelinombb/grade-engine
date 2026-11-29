package com.gradeengine.formula.domain;

import com.gradeengine.api.*;
import com.gradeengine.engine.ast.*;
import com.gradeengine.engine.functions.*;
import com.gradeengine.engine.interpreter.*;
import com.gradeengine.engine.io.*;
import com.gradeengine.engine.lexer.*;
import com.gradeengine.engine.parser.*;
import com.gradeengine.engine.validator.*;
import com.gradeengine.formula.application.*;
import com.gradeengine.formula.config.*;
import com.gradeengine.formula.infrastructure.persistence.*;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Identidade conceitual da fórmula (ex: "media_final_em").
 */
public record Formula(
    String id,
    String code,
    String name,
    String description,
    String category,
    String createdAt
) {
    public Formula {
        Objects.requireNonNull(code, "code não pode ser nulo");
        Objects.requireNonNull(name, "name não pode ser nulo");
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
        if (createdAt == null) {
            createdAt = Instant.now().toString();
        }
    }

    public static Formula criar(String code, String name, String description, String category) {
        return new Formula(UUID.randomUUID().toString(), code, name, description, category, Instant.now().toString());
    }
}
