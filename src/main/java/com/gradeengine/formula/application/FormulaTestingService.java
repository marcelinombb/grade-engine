package com.gradeengine.formula.application;

import com.gradeengine.engine.interpreter.ContextoDeCalculo;
import com.gradeengine.engine.interpreter.ErroDoMotor;
import com.gradeengine.engine.interpreter.GradeEngine;
import com.gradeengine.formula.domain.FormulaTestCase;
import com.gradeengine.formula.domain.FormulaVersion;
import com.gradeengine.formula.infrastructure.persistence.FormulaTestCaseRepository;
import com.gradeengine.formula.infrastructure.persistence.FormulaVersionRepository;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class FormulaTestingService {

    private final FormulaTestCaseRepository testCaseRepository;
    private final FormulaVersionRepository versionRepository;
    private final GradeEngine engine;

    public FormulaTestingService(
        FormulaTestCaseRepository testCaseRepository,
        FormulaVersionRepository versionRepository,
        GradeEngine engine
    ) {
        this.testCaseRepository = Objects.requireNonNull(testCaseRepository);
        this.versionRepository = Objects.requireNonNull(versionRepository);
        this.engine = engine != null ? engine : new GradeEngine();
    }

    public List<FormulaTestCase> listarPorFormulaEVersao(String formulaCode, String version) {
        FormulaVersion versao = obterVersao(formulaCode, version);
        return testCaseRepository.listarPorVersao(versao.id());
    }

    public FormulaTestCase adicionarCasoDeTeste(
        String formulaCode,
        String version,
        String description,
        Map<String, BigDecimal> inputs,
        BigDecimal expectedOutput
    ) {
        FormulaVersion versao = obterVersao(formulaCode, version);
        return testCaseRepository.salvar(FormulaTestCase.criar(versao.id(), description, inputs, expectedOutput));
    }

    public void removerCasoDeTeste(String testId) {
        testCaseRepository.deletar(testId);
    }

    public RelatorioTestes executarTestesPorFormulaEVersao(String formulaCode, String version) {
        return executarTestesDaVersao(obterVersao(formulaCode, version).id());
    }

    private FormulaVersion obterVersao(String formulaCode, String version) {
        return versionRepository.buscarPorFormulaEVersao(formulaCode, version)
            .orElseThrow(() -> new IllegalArgumentException("Versão não encontrada: " + version));
    }

    public RelatorioTestes executarTestesDaVersao(String versionId) {
        FormulaVersion versao = versionRepository.buscarPorId(versionId)
            .orElseThrow(() -> new IllegalArgumentException("Versão não encontrada: " + versionId));

        List<FormulaTestCase> testes = testCaseRepository.listarPorVersao(versionId);
        List<RelatorioTestes.ItemResultadoTeste> itens = new ArrayList<>();

        int passaram = 0;
        int falharam = 0;

        for (FormulaTestCase teste : testes) {
            ContextoDeCalculo contexto = ContextoDeCalculo.deDecimais(teste.inputs());
            try {
                BigDecimal resultado = engine.avaliarDecimal(
                    versao.expression(),
                    contexto,
                    versao.roundingPolicy()
                );

                boolean passou = resultado.compareTo(teste.expectedOutput()) == 0;
                testCaseRepository.salvar(teste.comResultado(passou));

                if (passou) {
                    passaram++;
                    itens.add(new RelatorioTestes.ItemResultadoTeste(
                        teste.id(), teste.description(), true, teste.expectedOutput(), resultado, null
                    ));
                } else {
                    falharam++;
                    itens.add(new RelatorioTestes.ItemResultadoTeste(
                        teste.id(), teste.description(), false, teste.expectedOutput(), resultado,
                        "Esperado " + teste.expectedOutput() + ", mas obteve " + resultado
                    ));
                }
            } catch (ErroDoMotor erro) {
                falharam++;
                testCaseRepository.salvar(teste.comResultado(false));
                itens.add(new RelatorioTestes.ItemResultadoTeste(
                    teste.id(), teste.description(), false, teste.expectedOutput(), null,
                    "Erro ao calcular fórmula: " + erro.getMessage()
                ));
            }
        }

        boolean todosPassaram = !testes.isEmpty() && falharam == 0;
        return new RelatorioTestes(todosPassaram, testes.size(), passaram, falharam, itens);
    }
}
