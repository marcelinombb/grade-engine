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
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Repository
public class FormulaVersionRepository {

    private final Map<String, FormulaVersion> porId = new ConcurrentHashMap<>();

    public FormulaVersion salvar(FormulaVersion versao) {
        porId.put(versao.id(), versao);
        return versao;
    }

    public Optional<FormulaVersion> buscarPorId(String id) {
        return Optional.ofNullable(porId.get(id));
    }

    public Optional<FormulaVersion> buscarPorFormulaEVersao(String formulaCode, String version) {
        return porId.values().stream()
            .filter(v -> v.formulaCode().equalsIgnoreCase(formulaCode) && v.version().equals(version))
            .findFirst();
    }

    public Optional<FormulaVersion> buscarUltimaPublicada(String formulaCode) {
        return porId.values().stream()
            .filter(v -> v.formulaCode().equalsIgnoreCase(formulaCode) && v.status() == StatusVersao.PUBLISHED)
            .max((v1, v2) -> {
                if (v1.publishedAt() == null || v2.publishedAt() == null) return 0;
                return v1.publishedAt().compareTo(v2.publishedAt());
            });
    }

    public List<FormulaVersion> listarPorFormula(String formulaCode) {
        return porId.values().stream()
            .filter(v -> v.formulaCode().equalsIgnoreCase(formulaCode))
            .toList();
    }

    public Collection<FormulaVersion> listarTodas() {
        return porId.values();
    }

    public void limpar() {
        porId.clear();
    }
}
