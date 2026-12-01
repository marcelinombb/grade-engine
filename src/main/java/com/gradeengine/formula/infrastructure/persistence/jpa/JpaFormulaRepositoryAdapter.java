package com.gradeengine.formula.infrastructure.persistence.jpa;

import com.gradeengine.formula.domain.Formula;
import com.gradeengine.formula.infrastructure.persistence.FormulaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.Optional;

@Repository
public class JpaFormulaRepositoryAdapter implements FormulaRepository {

    private final SpringDataFormulaRepository jpa;

    public JpaFormulaRepositoryAdapter(SpringDataFormulaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Formula salvar(Formula formula) {
        FormulaEntity saved = jpa.save(new FormulaEntity(
            formula.id(), formula.code(), formula.name(),
            formula.description(), formula.category(), formula.createdAt()
        ));
        return toDomain(saved);
    }

    @Override
    public Optional<Formula> buscarPorCodigo(String code) {
        return jpa.findById(code).map(this::toDomain);
    }

    @Override
    public Collection<Formula> listarTodas() {
        return jpa.findAll().stream().map(this::toDomain).toList();
    }

    @Override
    public void limpar() {
        jpa.deleteAll();
    }

    private Formula toDomain(FormulaEntity e) {
        return new Formula(e.getId(), e.getCode(), e.getName(), e.getDescription(), e.getCategory(), e.getCreatedAt());
    }
}
