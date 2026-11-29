package com.gradeengine.formula.application;

import com.gradeengine.api.*;
import com.gradeengine.engine.ast.*;
import com.gradeengine.engine.functions.*;
import com.gradeengine.engine.interpreter.*;
import com.gradeengine.engine.io.*;
import com.gradeengine.engine.lexer.*;
import com.gradeengine.engine.parser.*;
import com.gradeengine.engine.validator.*;
import com.gradeengine.formula.config.*;
import com.gradeengine.formula.domain.*;
import com.gradeengine.formula.infrastructure.persistence.*;

import java.util.List;
import java.util.Set;

public record ResultadoValidacaoContrato(
    boolean valido,
    Set<String> variaveisDetectadas,
    List<String> erros,
    List<String> avisos
) {
    public static ResultadoValidacaoContrato valido(Set<String> variaveis, List<String> avisos) {
        return new ResultadoValidacaoContrato(true, variaveis, List.of(), avisos != null ? avisos : List.of());
    }

    public static ResultadoValidacaoContrato invalido(List<String> erros) {
        return new ResultadoValidacaoContrato(false, Set.of(), erros != null ? erros : List.of(), List.of());
    }
}
