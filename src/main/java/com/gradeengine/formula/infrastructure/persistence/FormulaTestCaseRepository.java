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
public class FormulaTestCaseRepository {

    private final Map<String, FormulaTestCase> porId = new ConcurrentHashMap<>();

    public FormulaTestCase salvar(FormulaTestCase teste) {
        porId.put(teste.id(), teste);
        return teste;
    }

    public Optional<FormulaTestCase> buscarPorId(String id) {
        return Optional.ofNullable(porId.get(id));
    }

    public List<FormulaTestCase> listarPorVersao(String versionId) {
        return porId.values().stream()
            .filter(t -> t.versionId().equals(versionId))
            .toList();
    }

    public boolean deletar(String id) {
        return porId.remove(id) != null;
    }

    public void limpar() {
        porId.clear();
    }
}
