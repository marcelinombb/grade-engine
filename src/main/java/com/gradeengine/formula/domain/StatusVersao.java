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
