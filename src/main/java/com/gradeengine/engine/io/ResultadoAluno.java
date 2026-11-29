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
 * Resultado do cálculo de nota de um aluno específico. Um erro aqui
 * (fórmula referenciando uma avaliação que esse aluno não tem, por
 * exemplo) não deve interromper o processamento dos demais alunos do
 * mesmo lote -- por isso o erro é carregado como valor, não relançado.
 */
public sealed interface ResultadoAluno {

    String aluno();

    record Ok(String aluno, double nota) implements ResultadoAluno {}

    record Erro(String aluno, ErroDoMotor erro) implements ResultadoAluno {}
}
