package com.gradeengine.formula.config;

import com.gradeengine.engine.interpreter.PoliticaArredondamento;
import com.gradeengine.formula.application.FormulaLifecycleService;
import com.gradeengine.formula.domain.DefinicaoInput;
import com.gradeengine.formula.domain.Formula;
import com.gradeengine.formula.domain.FormulaTestCase;
import com.gradeengine.formula.domain.FormulaVersion;
import com.gradeengine.formula.infrastructure.persistence.FormulaRepository;
import com.gradeengine.formula.infrastructure.persistence.FormulaTestCaseRepository;
import com.gradeengine.formula.infrastructure.persistence.FormulaVersionRepository;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

@Component
public class DemoDataInitializer implements CommandLineRunner {

    private final FormulaRepository formulaRepo;
    private final FormulaVersionRepository versionRepo;
    private final FormulaTestCaseRepository testCaseRepo;
    private final FormulaLifecycleService lifecycleService;

    public DemoDataInitializer(
        FormulaRepository formulaRepo,
        FormulaVersionRepository versionRepo,
        FormulaTestCaseRepository testCaseRepo,
        FormulaLifecycleService lifecycleService
    ) {
        this.formulaRepo = formulaRepo;
        this.versionRepo = versionRepo;
        this.testCaseRepo = testCaseRepo;
        this.lifecycleService = lifecycleService;
    }

    @Override
    public void run(String... args) {
        if (!formulaRepo.listarTodas().isEmpty()) {
            return;
        }

        // Fórmula 1: Média Anual com Recuperação
        Formula f1 = lifecycleService.criarFormula(
            "MEDIA_ANUAL",
            "Média Anual com Recuperação",
            "Calcula a média de duas etapas regulares (N1 e N2). Se menor que 6.0, calcula a média entre a média regular e a prova de recuperação (REC).",
            "EDUCACAO_BASICA"
        );

        Map<String, DefinicaoInput> schema1 = Map.of(
            "N1", new DefinicaoInput("N1", "DECIMAL", BigDecimal.ZERO, BigDecimal.TEN, true, "Nota do 1º Semestre"),
            "N2", new DefinicaoInput("N2", "DECIMAL", BigDecimal.ZERO, BigDecimal.TEN, true, "Nota do 2º Semestre"),
            "REC", new DefinicaoInput("REC", "DECIMAL", BigDecimal.ZERO, BigDecimal.TEN, false, "Prova de Recuperação Semestral")
        );

        PoliticaArredondamento pol1 = new PoliticaArredondamento(1, RoundingMode.HALF_UP);

        FormulaVersion v1 = lifecycleService.criarVersao(
            f1.code(),
            "1.0",
            "SE(MEDIA(N1, N2) >= 6, MEDIA(N1, N2), MEDIA(MEDIA(N1, N2), SE_VAZIO(REC, 0)))",
            schema1,
            pol1
        );

        // Testes para v1
        testCaseRepo.salvar(FormulaTestCase.criar(
            v1.id(),
            "Aprovado direto sem necessidade de recuperação",
            Map.of("N1", new BigDecimal("7.0"), "N2", new BigDecimal("8.0")),
            new BigDecimal("7.5")
        ));

        testCaseRepo.salvar(FormulaTestCase.criar(
            v1.id(),
            "Recuperação aplicada com sucesso",
            Map.of("N1", new BigDecimal("4.0"), "N2", new BigDecimal("4.0"), "REC", new BigDecimal("8.0")),
            new BigDecimal("6.0")
        ));

        testCaseRepo.salvar(FormulaTestCase.criar(
            v1.id(),
            "Recuperação insuficiente para aprovação",
            Map.of("N1", new BigDecimal("2.0"), "N2", new BigDecimal("4.0"), "REC", new BigDecimal("4.0")),
            new BigDecimal("3.5")
        ));

        // Fórmula 2: Média Ponderada Universitária
        Formula f2 = lifecycleService.criarFormula(
            "MEDIA_PONDERADA_GRADUACAO",
            "Média Ponderada da Graduação (P1x2 + P2x3 + Trabx1)",
            "Ponderação clássica de graduação: P1 tem peso 2, P2 tem peso 3 e Trabalhos tem peso 1.",
            "ENSINO_SUPERIOR"
        );

        Map<String, DefinicaoInput> schema2 = Map.of(
            "P1", new DefinicaoInput("P1", "DECIMAL", BigDecimal.ZERO, BigDecimal.TEN, true, "Prova Teórica 1"),
            "P2", new DefinicaoInput("P2", "DECIMAL", BigDecimal.ZERO, BigDecimal.TEN, true, "Prova Teórica 2"),
            "TRAB", new DefinicaoInput("TRAB", "DECIMAL", BigDecimal.ZERO, BigDecimal.TEN, true, "Nota de Trabalhos e Seminários")
        );

        FormulaVersion v2 = lifecycleService.criarVersao(
            f2.code(),
            "1.0",
            "ARRED((P1 * 2 + P2 * 3 + TRAB * 1) / 6, 2)",
            schema2,
            new PoliticaArredondamento(2, RoundingMode.HALF_UP)
        );

        testCaseRepo.salvar(FormulaTestCase.criar(
            v2.id(),
            "Notas excelentes em todas as frentes",
            Map.of("P1", new BigDecimal("8.0"), "P2", new BigDecimal("9.0"), "TRAB", new BigDecimal("10.0")),
            new BigDecimal("8.83")
        ));

        testCaseRepo.salvar(FormulaTestCase.criar(
            v2.id(),
            "Desempenho mediano",
            Map.of("P1", new BigDecimal("6.0"), "P2", new BigDecimal("5.0"), "TRAB", new BigDecimal("7.0")),
            new BigDecimal("5.67")
        ));
    }
}
