package com.gradeengine.engine.io;

import com.gradeengine.api.*;
import com.gradeengine.engine.ast.*;
import com.gradeengine.engine.functions.*;
import com.gradeengine.engine.interpreter.*;
import com.gradeengine.engine.lexer.*;
import com.gradeengine.engine.parser.*;
import com.gradeengine.engine.validator.*;
import com.gradeengine.formula.application.*;
import com.gradeengine.formula.config.*;
import com.gradeengine.formula.domain.*;
import com.gradeengine.formula.infrastructure.persistence.*;


/**
 * Uma linha de entrada (CSV ou JSON) já traduzida para o contexto de
 * cálculo do motor, mantendo o identificador do aluno para reassociar o
 * resultado depois.
 */
public record ContextoDeAluno(String aluno, ContextoDeCalculo contexto) {
}
