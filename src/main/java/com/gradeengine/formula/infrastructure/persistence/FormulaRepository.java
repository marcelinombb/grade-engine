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

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Repository
public class FormulaRepository {

    private final Map<String, Formula> porCodigo = new ConcurrentHashMap<>();

    public Formula salvar(Formula formula) {
        porCodigo.put(formula.code(), formula);
        return formula;
    }

    public Optional<Formula> buscarPorCodigo(String code) {
        return Optional.ofNullable(porCodigo.get(code));
    }

    public Collection<Formula> listarTodas() {
        return porCodigo.values();
    }

    public void limpar() {
        porCodigo.clear();
    }
}
