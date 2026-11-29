package com.gradeengine.platform.repository;

import com.gradeengine.platform.domain.FormulaExecution;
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
