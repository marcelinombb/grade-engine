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

import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@Service
public class FormulaLifecycleService {

    private final FormulaRepository formulaRepository;
    private final FormulaVersionRepository versionRepository;
    private final FormulaValidatorService validatorService;
    private final FormulaTestingService testingService;

    public FormulaLifecycleService(
        FormulaRepository formulaRepository,
        FormulaVersionRepository versionRepository,
        FormulaValidatorService validatorService,
        FormulaTestingService testingService
    ) {
        this.formulaRepository = Objects.requireNonNull(formulaRepository);
        this.versionRepository = Objects.requireNonNull(versionRepository);
        this.validatorService = Objects.requireNonNull(validatorService);
        this.testingService = Objects.requireNonNull(testingService);
    }

    public Formula criarFormula(String code, String name, String description, String category) {
        if (formulaRepository.buscarPorCodigo(code).isPresent()) {
            throw new IllegalArgumentException("Já existe uma fórmula com o código: " + code);
        }
        Formula formula = Formula.criar(code, name, description, category);
        return formulaRepository.salvar(formula);
    }

    public FormulaVersion criarVersao(
        String formulaCode,
        String version,
        String expression,
        Map<String, DefinicaoInput> schema,
        PoliticaArredondamento roundingPolicy
    ) {
        Formula formula = formulaRepository.buscarPorCodigo(formulaCode)
            .orElseThrow(() -> new IllegalArgumentException("Fórmula não encontrada: " + formulaCode));

        if (versionRepository.buscarPorFormulaEVersao(formulaCode, version).isPresent()) {
            throw new IllegalArgumentException("A versão " + version + " já existe para a fórmula " + formulaCode);
        }

        FormulaVersion versao = FormulaVersion.criarRascunho(formula.code(), version, expression, schema, roundingPolicy);
        return versionRepository.salvar(versao);
    }

    public FormulaVersion atualizarVersao(
        String versionId,
        String novaExpressao,
        Map<String, DefinicaoInput> novoSchema,
        PoliticaArredondamento novaPolitica
    ) {
        FormulaVersion versao = versionRepository.buscarPorId(versionId)
            .orElseThrow(() -> new IllegalArgumentException("Versão não encontrada: " + versionId));

        FormulaVersion atualizada = versao.atualizar(novaExpressao, novoSchema, novaPolitica);
        return versionRepository.salvar(atualizada);
    }

    public FormulaVersion publicarVersao(String versionId, String autor) {
        FormulaVersion versao = versionRepository.buscarPorId(versionId)
            .orElseThrow(() -> new IllegalArgumentException("Versão não encontrada: " + versionId));

        if (versao.status().isImutavel()) {
            throw new IllegalStateException("A versão já está com status " + versao.status() + " e não pode ser republicada.");
        }

        // 1. Validação de contrato
        ResultadoValidacaoContrato resultadoValidacao = validatorService.validar(versao);
        if (!resultadoValidacao.valido()) {
            throw new IllegalStateException("Falha de validação estática: " + String.join("; ", resultadoValidacao.erros()));
        }

        // 2. Execução da suíte de testes (Test Harness)
        RelatorioTestes relatorio = testingService.executarTestesDaVersao(versionId);
        if (relatorio.total() == 0) {
            throw new IllegalStateException("Para publicar uma versão, é obrigatório cadastrar e aprovar ao menos 1 caso de teste.");
        }
        if (!relatorio.todosPassaram()) {
            throw new IllegalStateException("Não é permitido publicar fórmula com testes falhando (" + relatorio.falhou() + " falha(s)).");
        }

        // 3. Deprecia a versão publicada anterior, se houver
        Optional<FormulaVersion> versaoAnterior = versionRepository.buscarUltimaPublicada(versao.formulaCode());
        versaoAnterior.ifPresent(anterior -> {
            if (!anterior.id().equals(versao.id())) {
                versionRepository.salvar(anterior.deprecar());
            }
        });

        // 4. Marca e trava como PUBLISHED (imutável)
        FormulaVersion publicada = versao.publicar(autor);
        return versionRepository.salvar(publicada);
    }
}
