package com.gradeengine.platform.repository;

import com.gradeengine.platform.domain.Formula;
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
