package com.gradeengine.engine.functions;

import com.gradeengine.api.*;
import com.gradeengine.engine.ast.*;
import com.gradeengine.engine.interpreter.*;
import com.gradeengine.engine.io.*;
import com.gradeengine.engine.lexer.*;
import com.gradeengine.engine.parser.*;
import com.gradeengine.engine.validator.*;
import com.gradeengine.formula.application.*;
import com.gradeengine.formula.config.*;
import com.gradeengine.formula.domain.*;
import com.gradeengine.formula.infrastructure.persistence.*;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Catálogo central de funções do motor. Oferece busca O(1) case-insensitive
 * e registro dinâmico de novas funções.
 */
public final class CatalogoDeFuncoes {

    private static final CatalogoDeFuncoes INSTANCIA_PADRAO = new CatalogoDeFuncoes();

    private final Map<String, Funcao> funcoesPorNome = new ConcurrentHashMap<>();
    private final Map<String, Funcao> funcoesCanonicas = new LinkedHashMap<>();

    public CatalogoDeFuncoes() {
        registrarPadroes();
    }

    public static CatalogoDeFuncoes padrao() {
        return INSTANCIA_PADRAO;
    }

    private void registrarPadroes() {
        registrar(new FuncaoMedia());
        registrar(new FuncaoSe());
        registrar(new FuncaoMin());
        registrar(new FuncaoMax());
        registrar(new FuncaoSeVazio());
        registrar(new FuncaoRound());
        registrar(new FuncaoSoma());
        registrar(new FuncaoLimitar());
        registrar(new FuncaoMediaMaiores());
        registrar(new FuncaoMediaPonderada());
    }

    public synchronized void registrar(Funcao funcao) {
        String nomeCanonico = normalizar(funcao.nome());
        funcoesPorNome.put(nomeCanonico, funcao);
        funcoesCanonicas.put(nomeCanonico, funcao);

        for (String alias : funcao.aliases()) {
            funcoesPorNome.put(normalizar(alias), funcao);
        }
    }

    public Optional<Funcao> buscar(String nome) {
        if (nome == null) return Optional.empty();
        return Optional.ofNullable(funcoesPorNome.get(normalizar(nome)));
    }

    public boolean contem(String nome) {
        if (nome == null) return false;
        return funcoesPorNome.containsKey(normalizar(nome));
    }

    public Collection<Funcao> todas() {
        return Collections.unmodifiableCollection(funcoesCanonicas.values());
    }

    private static String normalizar(String nome) {
        return nome.trim().toLowerCase(Locale.ROOT);
    }
}
