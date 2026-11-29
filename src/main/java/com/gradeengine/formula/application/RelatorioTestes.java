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

import java.math.BigDecimal;
import java.util.List;

public record RelatorioTestes(
    boolean todosPassaram,
    int total,
    int passou,
    int falhou,
    List<ItemResultadoTeste> itens
) {
    public record ItemResultadoTeste(
        String testId,
        String descricao,
        boolean passou,
        BigDecimal esperado,
        BigDecimal obtido,
        String mensagemErro
    ) {}
}
