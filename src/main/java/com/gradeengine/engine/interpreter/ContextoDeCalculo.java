package com.gradeengine.engine.interpreter;

import com.gradeengine.api.*;
import com.gradeengine.engine.ast.*;
import com.gradeengine.engine.functions.*;
import com.gradeengine.engine.io.*;
import com.gradeengine.engine.lexer.*;
import com.gradeengine.engine.parser.*;
import com.gradeengine.engine.validator.*;
import com.gradeengine.formula.application.*;
import com.gradeengine.formula.config.*;
import com.gradeengine.formula.domain.*;
import com.gradeengine.formula.infrastructure.persistence.*;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public final class ContextoDeCalculo {

    private final Map<String, BigDecimal> notas = new HashMap<>();

    public ContextoDeCalculo() {
    }

    public ContextoDeCalculo(Map<String, Double> notasIniciais) {
        if (notasIniciais != null) {
            notasIniciais.forEach(this::adicionar);
        }
    }

    public static ContextoDeCalculo de(Map<String, Double> notas) {
        return new ContextoDeCalculo(notas);
    }

    public static ContextoDeCalculo deDecimais(Map<String, BigDecimal> notas) {
        ContextoDeCalculo ctx = new ContextoDeCalculo();
        if (notas != null) {
            notas.forEach(ctx::adicionar);
        }
        return ctx;
    }

    public static ContextoDeCalculo vazio() {
        return new ContextoDeCalculo();
    }

    public ContextoDeCalculo adicionar(String codigo, double nota) {
        notas.put(codigo, BigDecimal.valueOf(nota));
        return this;
    }

    public ContextoDeCalculo adicionar(String codigo, BigDecimal nota) {
        notas.put(codigo, nota);
        return this;
    }

    public Optional<Double> buscar(String codigo) {
        BigDecimal val = notas.get(codigo);
        return val != null ? Optional.of(val.doubleValue()) : Optional.empty();
    }

    public Optional<BigDecimal> buscarDecimal(String codigo) {
        return Optional.ofNullable(notas.get(codigo));
    }

    public Double obter(String codigo) {
        BigDecimal val = notas.get(codigo);
        return val != null ? val.doubleValue() : null;
    }

    public BigDecimal obterDecimal(String codigo) {
        return notas.get(codigo);
    }

    public boolean contem(String codigo) {
        return notas.containsKey(codigo);
    }

    public Map<String, Double> notas() {
        Map<String, Double> mapaDouble = new HashMap<>();
        notas.forEach((k, v) -> mapaDouble.put(k, v != null ? v.doubleValue() : null));
        return Collections.unmodifiableMap(mapaDouble);
    }

    public Map<String, BigDecimal> notasDecimais() {
        return Collections.unmodifiableMap(notas);
    }

    public ContextoDeCalculo copia() {
        return ContextoDeCalculo.deDecimais(this.notas);
    }
}
