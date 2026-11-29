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
import java.util.Map;

public record ResultadoLoteExecucao(
    String formulaCode,
    String versionUsed,
    int totalProcessado,
    int sucessos,
    int falhas,
    List<ItemSaidaLote> itens
) {
    public record ItemEntradaLote(
        String contextReference,
        Map<String, BigDecimal> inputs
    ) {}

    public record ItemSaidaLote(
        String contextReference,
        boolean sucesso,
        BigDecimal resultado,
        String executionId,
        String erro
    ) {}
}
