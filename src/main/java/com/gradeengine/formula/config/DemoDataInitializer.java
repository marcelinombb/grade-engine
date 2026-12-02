package com.gradeengine.formula.config;

import com.gradeengine.engine.interpreter.PoliticaArredondamento;
import com.gradeengine.formula.application.FormulaLifecycleService;
import com.gradeengine.formula.domain.DefinicaoInput;
import com.gradeengine.formula.domain.Formula;
import com.gradeengine.formula.domain.FormulaTestCase;
import com.gradeengine.formula.domain.FormulaVersion;
import com.gradeengine.formula.domain.TipoSaida;
import com.gradeengine.formula.infrastructure.persistence.FormulaRepository;
import com.gradeengine.formula.infrastructure.persistence.FormulaTestCaseRepository;
import com.gradeengine.formula.infrastructure.persistence.FormulaVersionRepository;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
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

        PoliticaArredondamento pol1Casa = new PoliticaArredondamento(1, RoundingMode.HALF_UP);

        // 3. Média Bimestral Simples (Redes Públicas e Educação Básica)
        seedFormula(
            "MEDIA_BIMESTRAL",
            "Média Bimestral Simples (4 Bimestres)",
            "Média aritmética clássica dos 4 bimestres do ano letivo (padrão LDB em redes estaduais e municipais).",
            "EDUCACAO_BASICA",
            "MEDIA(B1, B2, B3, B4)",
            Map.of(
                "B1", inp("B1", 10, true, "1º Bimestre"),
                "B2", inp("B2", 10, true, "2º Bimestre"),
                "B3", inp("B3", 10, true, "3º Bimestre"),
                "B4", inp("B4", 10, true, "4º Bimestre")
            ),
            pol1Casa,
            List.of(
                new TestSeed("Aprovado com notas regulares",
                    Map.of("B1", dec("7.0"), "B2", dec("8.0"), "B3", dec("6.0"), "B4", dec("9.0")), dec("7.5")),
                new TestSeed("Média exata no corte 6,0",
                    Map.of("B1", dec("6.0"), "B2", dec("6.0"), "B3", dec("5.0"), "B4", dec("7.0")), dec("6.0"))
            )
        );

        // 4. Média Trimestral com Pesos Crescentes (1, 2, 3)
        seedFormula(
            "MEDIA_TRIMESTRAL_PESOS",
            "Média Trimestral Ponderada (Pesos 1, 2, 3)",
            "Ponderação crescente por trimestre (T1 peso 1, T2 peso 2, T3 peso 3), comum em colégios particulares, IFs e ETECs.",
            "EDUCACAO_BASICA",
            "MEDIA_PONDERADA(T1, 1, T2, 2, T3, 3)",
            Map.of(
                "T1", inp("T1", 10, true, "1º Trimestre (Peso 1)"),
                "T2", inp("T2", 10, true, "2º Trimestre (Peso 2)"),
                "T3", inp("T3", 10, true, "3º Trimestre (Peso 3)")
            ),
            pol1Casa,
            List.of(
                new TestSeed("Evolução crescente ao longo do ano",
                    Map.of("T1", dec("5.0"), "T2", dec("7.0"), "T3", dec("9.0")), dec("7.7")),
                new TestSeed("Notas uniformes",
                    Map.of("T1", dec("6.0"), "T2", dec("6.0"), "T3", dec("6.0")), dec("6.0"))
            )
        );

        // 5. Soma Acumulada Anual (0..100 pontos)
        seedFormula(
            "SOMA_PONTOS_ANUAL",
            "Soma Acumulada Anual (0 a 100 pontos)",
            "Somatório de pontos distribuídos nos 4 bimestres com teto de 100 pontos (comum em redes estaduais como MG e PR).",
            "EDUCACAO_BASICA",
            "LIMITAR(SOMA(B1, B2, B3, B4), 0, 100)",
            Map.of(
                "B1", inp("B1", 30, true, "Pontos do 1º Bimestre"),
                "B2", inp("B2", 30, true, "Pontos do 2º Bimestre"),
                "B3", inp("B3", 30, true, "Pontos do 3º Bimestre"),
                "B4", inp("B4", 30, true, "Pontos do 4º Bimestre")
            ),
            pol1Casa,
            List.of(
                new TestSeed("Pontuação anual dentro do limite",
                    Map.of("B1", dec("18.0"), "B2", dec("20.0"), "B3", dec("22.0"), "B4", dec("25.0")), dec("85.0")),
                new TestSeed("Teto travado em 100 pontos",
                    Map.of("B1", dec("28.0"), "B2", dec("28.0"), "B3", dec("28.0"), "B4", dec("28.0")), dec("100.0"))
            )
        );

        // 6. Recuperação Paralela Substitutiva por Etapa
        seedFormula(
            "RECUPERACAO_PARALELA_ETAPAS",
            "Recuperação Paralela Substitutiva por Etapa",
            "Em cada semestre prevalece a maior nota entre a avaliação regular e a recuperação paralela (nunca prejudica o aluno).",
            "EDUCACAO_BASICA",
            "// Em cada semestre prevalece a maior nota entre a regular e a recuperação paralela\n" +
            "DEFINIR s1 = MAIOR(N1, SE_VAZIO(REC1, 0))\n" +
            "DEFINIR s2 = MAIOR(N2, SE_VAZIO(REC2, 0))\n" +
            "RETORNAR MEDIA(s1, s2)",
            Map.of(
                "N1", inp("N1", 10, true, "Nota Regular 1º Semestre"),
                "REC1", inp("REC1", 10, false, "Recuperação Paralela 1º Semestre"),
                "N2", inp("N2", 10, true, "Nota Regular 2º Semestre"),
                "REC2", inp("REC2", 10, false, "Recuperação Paralela 2º Semestre")
            ),
            pol1Casa,
            List.of(
                new TestSeed("REC1 substitui N1 menor",
                    Map.of("N1", dec("4.0"), "N2", dec("8.0"), "REC1", dec("7.0")), dec("7.5")),
                new TestSeed("Recuperação menor não reduz a nota original",
                    Map.of("N1", dec("7.0"), "N2", dec("8.0"), "REC1", dec("3.0"), "REC2", dec("5.0")), dec("7.5"))
            )
        );

        // 7. Recuperação com Teto Máximo 6,0
        seedFormula(
            "RECUPERACAO_COM_TETO",
            "Recuperação com Teto Máximo (6,0)",
            "Aluno que vai para recuperação pode atingir no máximo 6,0 na nota de recuperação, preservando sua média se for maior.",
            "EDUCACAO_BASICA",
            "// Recuperação com teto máximo 6,0 (nunca reduz a média original)\n" +
            "DEFINIR media = MEDIA(N1, N2)\n" +
            "SE media >= 6 ENTAO\n" +
            "  RETORNAR media\n" +
            "SENAO\n" +
            "  RETORNAR MAIOR(media, MENOR(SE_VAZIO(REC, 0), 6))\n" +
            "FIM",
            Map.of(
                "N1", inp("N1", 10, true, "Nota 1"),
                "N2", inp("N2", 10, true, "Nota 2"),
                "REC", inp("REC", 10, false, "Prova de Recuperação (teto 6,0)")
            ),
            pol1Casa,
            List.of(
                new TestSeed("Aprovado direto acima de 6,0",
                    Map.of("N1", dec("7.0"), "N2", dec("8.0")), dec("7.5")),
                new TestSeed("Recuperação 9,5 limitada ao teto 6,0",
                    Map.of("N1", dec("4.0"), "N2", dec("4.0"), "REC", dec("9.5")), dec("6.0")),
                new TestSeed("Recuperação inferior preserva a média anterior",
                    Map.of("N1", dec("5.0"), "N2", dec("5.0"), "REC", dec("3.0")), dec("5.0"))
            )
        );

        // 8. Fechamento com Exame Final 60/40
        seedFormula(
            "FECHAMENTO_EXAME_60_40",
            "Fechamento com Exame Final (60/40)",
            "Média >= 7 aprova direto; entre 4 e 6,9 faz exame ponderado (60% média + 40% exame) sem nunca piorar; < 4 reprova.",
            "ENSINO_SUPERIOR",
            "// Aprovado >= 7 | Exame 60/40 entre 4 e 6,9 | Reprovado < 4\n" +
            "DEFINIR media = MEDIA_PONDERADA(P1, 2, P2, 3, TRAB, 1)\n" +
            "SE media >= 7 ENTAO\n" +
            "  RETORNAR media\n" +
            "SENAO SE media >= 4 ENTAO\n" +
            "  DEFINIR pos_exame = MEDIA_PONDERADA(media, 6, SE_VAZIO(EXAME, 0), 4)\n" +
            "  RETORNAR MAIOR(media, pos_exame)\n" +
            "SENAO\n" +
            "  RETORNAR media\n" +
            "FIM",
            Map.of(
                "P1", inp("P1", 10, true, "Prova 1 (Peso 2)"),
                "P2", inp("P2", 10, true, "Prova 2 (Peso 3)"),
                "TRAB", inp("TRAB", 10, true, "Trabalhos (Peso 1)"),
                "EXAME", inp("EXAME", 10, false, "Exame Final (Peso 40%)")
            ),
            pol1Casa,
            List.of(
                new TestSeed("Aprovação direta sem exame",
                    Map.of("P1", dec("8.0"), "P2", dec("8.0"), "TRAB", dec("8.0")), dec("8.0")),
                new TestSeed("Exame 60/40 eleva média 5,0 para 6,0",
                    Map.of("P1", dec("5.0"), "P2", dec("5.0"), "TRAB", dec("5.0"), "EXAME", dec("7.5")), dec("6.0")),
                new TestSeed("Exame baixo não reduz média original",
                    Map.of("P1", dec("5.0"), "P2", dec("5.0"), "TRAB", dec("5.0"), "EXAME", dec("2.0")), dec("5.0")),
                new TestSeed("Média abaixo de 4,0 sem direito a exame",
                    Map.of("P1", dec("3.0"), "P2", dec("3.0"), "TRAB", dec("3.0"), "EXAME", dec("10.0")), dec("3.0"))
            )
        );

        // 9. Prova Substitutiva (3 Maiores de 4)
        seedFormula(
            "PROVA_SUBSTITUTIVA_3_MAIORES",
            "Prova Substitutiva (3 Maiores de 4)",
            "Calcula a média das 3 maiores notas entre P1, P2, P3 e SUB (substitui automaticamente a menor se SUB for maior).",
            "ENSINO_SUPERIOR",
            "// SUB substitui automaticamente a menor entre P1, P2 e P3 se for maior\n" +
            "MEDIA_MAIORES(3, P1, P2, P3, SE_VAZIO(SUB, 0))",
            Map.of(
                "P1", inp("P1", 10, true, "Prova 1"),
                "P2", inp("P2", 10, true, "Prova 2"),
                "P3", inp("P3", 10, true, "Prova 3"),
                "SUB", inp("SUB", 10, false, "Prova Substitutiva (opcional)")
            ),
            pol1Casa,
            List.of(
                new TestSeed("SUB 9,0 descarta P2 = 3,0",
                    Map.of("P1", dec("8.0"), "P2", dec("3.0"), "P3", dec("7.0"), "SUB", dec("9.0")), dec("8.0")),
                new TestSeed("Sem SUB informada considera apenas P1, P2 e P3",
                    Map.of("P1", dec("7.0"), "P2", dec("8.0"), "P3", dec("9.0")), dec("8.0")),
                new TestSeed("SUB menor que todas as provas é descartada",
                    Map.of("P1", dec("7.0"), "P2", dec("8.0"), "P3", dec("9.0"), "SUB", dec("4.0")), dec("8.0"))
            )
        );

        // 10. Situação Semestral Categórica (Nota e Frequência)
        Formula fCat = lifecycleService.criarFormula(
            "SITUACAO_SEMESTRAL",
            "Situação Semestral (Nota e Frequência)",
            "Decide a situação oficial do aluno sem distorcer a nota numérica (REPROVADO_FALTA, APROVADO, EXAME ou REPROVADO_NOTA).",
            "EDUCACAO_BASICA"
        );
        FormulaVersion vCat = lifecycleService.criarVersao(
            fCat.code(),
            "1.0",
            "// Regra oficial de situação semestral (Frequência mínima 75%)\n" +
            "DEFINIR media = MEDIA(N1, N2)\n" +
            "SE FREQ < 75 ENTAO\n" +
            "  RETORNAR \"REPROVADO_FALTA\"\n" +
            "SENAO SE media >= 7 ENTAO\n" +
            "  RETORNAR \"APROVADO\"\n" +
            "SENAO SE media >= 4 ENTAO\n" +
            "  RETORNAR \"EXAME\"\n" +
            "SENAO\n" +
            "  RETORNAR \"REPROVADO_NOTA\"\n" +
            "FIM",
            Map.of(
                "N1", inp("N1", 10, true, "Nota do 1º Semestre"),
                "N2", inp("N2", 10, true, "Nota do 2º Semestre"),
                "FREQ", inp("FREQ", 100, true, "Frequência (%)")
            ),
            pol1Casa,
            TipoSaida.CATEGORICAL,
            List.of("APROVADO", "EXAME", "REPROVADO_NOTA", "REPROVADO_FALTA")
        );
        testCaseRepo.salvar(FormulaTestCase.criarCategorico(
            vCat.id(), "Frequência insuficiente mesmo com média alta",
            Map.of("N1", dec("9.0"), "N2", dec("9.0"), "FREQ", dec("60.0")), "REPROVADO_FALTA"
        ));
        testCaseRepo.salvar(FormulaTestCase.criarCategorico(
            vCat.id(), "Aprovado direto por média e frequência",
            Map.of("N1", dec("8.0"), "N2", dec("7.0"), "FREQ", dec("85.0")), "APROVADO"
        ));
        testCaseRepo.salvar(FormulaTestCase.criarCategorico(
            vCat.id(), "Encaminhado para exame final",
            Map.of("N1", dec("5.0"), "N2", dec("5.0"), "FREQ", dec("80.0")), "EXAME"
        ));
        testCaseRepo.salvar(FormulaTestCase.criarCategorico(
            vCat.id(), "Reprovado por nota insuficiente",
            Map.of("N1", dec("2.0"), "N2", dec("3.0"), "FREQ", dec("90.0")), "REPROVADO_NOTA"
        ));
    }

    private record TestSeed(String description, Map<String, BigDecimal> inputs, BigDecimal expectedOutput) {}

    private void seedFormula(
        String code,
        String name,
        String description,
        String category,
        String expression,
        Map<String, DefinicaoInput> schema,
        PoliticaArredondamento policy,
        List<TestSeed> tests
    ) {
        Formula f = lifecycleService.criarFormula(code, name, description, category);
        FormulaVersion v = lifecycleService.criarVersao(f.code(), "1.0", expression, schema, policy);
        for (TestSeed tc : tests) {
            testCaseRepo.salvar(FormulaTestCase.criar(v.id(), tc.description(), tc.inputs(), tc.expectedOutput()));
        }
    }

    private static DefinicaoInput inp(String nome, int max, boolean obrigatorio, String descricao) {
        return new DefinicaoInput(nome, "DECIMAL", BigDecimal.ZERO, BigDecimal.valueOf(max), obrigatorio, descricao);
    }

    private static BigDecimal dec(String val) {
        return new BigDecimal(val);
    }
}
