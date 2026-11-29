package com.gradeengine.formula.infrastructure.persistence;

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
import com.gradeengine.formula.domain.*;

import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Repository
public class FormulaExecutionRepository {

    private final Map<String, FormulaExecution> porId = new ConcurrentHashMap<>();

    public FormulaExecution salvar(FormulaExecution execucao) {
        porId.put(execucao.id(), execucao);
        return execucao;
    }

    public Optional<FormulaExecution> buscarPorId(String id) {
        return Optional.ofNullable(porId.get(id));
    }

    public List<FormulaExecution> listarPorFormula(String formulaCode) {
        return porId.values().stream()
            .filter(e -> e.formulaCode().equalsIgnoreCase(formulaCode))
            .toList();
    }

    public void limpar() {
        porId.clear();
    }
}
