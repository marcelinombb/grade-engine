package com.gradeengine.api;

import com.gradeengine.engine.interpreter.PoliticaArredondamento;
import com.gradeengine.engine.interpreter.ResultadoAvaliacao;
import com.gradeengine.engine.interpreter.ResultadoMeta;
import com.gradeengine.formula.application.FormulaExecutionService;
import com.gradeengine.formula.application.FormulaLifecycleService;
import com.gradeengine.formula.application.FormulaTestingService;
import com.gradeengine.formula.application.RelatorioTestes;
import com.gradeengine.formula.application.ResultadoLoteExecucao;
import com.gradeengine.formula.application.ResultadoValidacaoContrato;
import com.gradeengine.formula.domain.Formula;
import com.gradeengine.formula.domain.FormulaExecution;
import com.gradeengine.formula.domain.FormulaTestCase;
import com.gradeengine.formula.domain.FormulaVersion;
import com.gradeengine.formula.domain.TipoSaida;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@CrossOrigin(origins = "*")
@RequestMapping("/api/v1/formulas")
@Tag(name = "Fórmulas Acadêmicas", description = "Gestão de fórmulas, versões, Test Harness, simulação passo a passo, análise de meta e execução oficial")
public class FormulaController {

    private final FormulaLifecycleService lifecycleService;
    private final FormulaTestingService testingService;
    private final FormulaExecutionService executionService;

    public FormulaController(
        FormulaLifecycleService lifecycleService,
        FormulaTestingService testingService,
        FormulaExecutionService executionService
    ) {
        this.lifecycleService = lifecycleService;
        this.testingService = testingService;
        this.executionService = executionService;
    }

    // 1. Gestão de Fórmulas

    @PostMapping
    public ResponseEntity<Formula> criarFormula(@RequestBody FormulaDtos.CriarFormulaRequest body) {
        Formula criada = lifecycleService.criarFormula(
            body.code(),
            body.name(),
            body.descricaoSegura(),
            body.categoriaSegura()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(criada);
    }

    @GetMapping
    public ResponseEntity<Collection<Formula>> listarFormulas() {
        return ResponseEntity.ok(lifecycleService.listarFormulas());
    }

    @GetMapping("/{code}")
    public ResponseEntity<Formula> obterFormula(@PathVariable("code") String code) {
        return lifecycleService.buscarFormula(code)
            .map(ResponseEntity::ok)
            .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).build());
    }

    // 2. Versões e Ciclo de Vida

    @GetMapping("/{code}/versions")
    public ResponseEntity<List<FormulaVersion>> listarVersoes(@PathVariable("code") String code) {
        return ResponseEntity.ok(lifecycleService.listarVersoes(code));
    }

    @PostMapping("/{code}/versions")
    public ResponseEntity<FormulaVersion> criarVersao(
        @PathVariable("code") String code,
        @RequestBody FormulaDtos.SalvarVersaoRequest body
    ) {
        String expressao = body.expressaoOu("");
        var schema = body.schemaOu(Map.of());
        PoliticaArredondamento politica = body.politicaOu(PoliticaArredondamento.padrao());
        TipoSaida outputType = body.outputTypeOu(TipoSaida.NUMERIC);
        List<String> allowedOutputs = body.allowedOutputsOu(List.of());

        Optional<FormulaVersion> existente = lifecycleService.buscarVersao(code, body.version());
        if (existente.isPresent()) {
            if (!existente.get().status().isImutavel()) {
                FormulaVersion atualizada = lifecycleService.atualizarVersao(
                    existente.get().id(), expressao, schema, politica, outputType, allowedOutputs
                );
                return ResponseEntity.ok(atualizada);
            }
            throw new IllegalArgumentException("A versão " + body.version() + " já existe e está imutável.");
        }

        FormulaVersion versao = lifecycleService.criarVersao(
            code, body.version(), expressao, schema, politica, outputType, allowedOutputs
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(versao);
    }

    @PutMapping("/{code}/versions/{version}")
    public ResponseEntity<FormulaVersion> atualizarVersao(
        @PathVariable("code") String code,
        @PathVariable("version") String version,
        @RequestBody FormulaDtos.SalvarVersaoRequest body
    ) {
        FormulaVersion versao = lifecycleService.obterVersao(code, version);
        FormulaVersion atualizada = lifecycleService.atualizarVersao(
            versao.id(),
            body.expressaoOu(versao.expression()),
            body.schemaOu(versao.inputsSchema()),
            body.politicaOu(versao.roundingPolicy()),
            body.outputTypeOu(versao.outputType()),
            body.allowedOutputsOu(versao.allowedOutputs())
        );
        return ResponseEntity.ok(atualizada);
    }

    @GetMapping("/{code}/versions/{version}")
    public ResponseEntity<FormulaVersion> obterVersao(
        @PathVariable("code") String code,
        @PathVariable("version") String version
    ) {
        return ResponseEntity.ok(lifecycleService.obterVersao(code, version));
    }

    @PostMapping("/{code}/versions/{version}/validate")
    public ResponseEntity<ResultadoValidacaoContrato> validarVersao(
        @PathVariable("code") String code,
        @PathVariable("version") String version
    ) {
        ResultadoValidacaoContrato res = lifecycleService.validarVersao(code, version);
        return ResponseEntity.status(res.valido() ? HttpStatus.OK : HttpStatus.UNPROCESSABLE_ENTITY).body(res);
    }

    // 3. Test Harness

    @GetMapping("/{code}/versions/{version}/tests")
    public ResponseEntity<List<FormulaTestCase>> listarTestes(
        @PathVariable("code") String code,
        @PathVariable("version") String version
    ) {
        return ResponseEntity.ok(testingService.listarPorFormulaEVersao(code, version));
    }

    @PostMapping("/{code}/versions/{version}/tests")
    public ResponseEntity<FormulaTestCase> adicionarCasoDeTeste(
        @PathVariable("code") String code,
        @PathVariable("version") String version,
        @RequestBody FormulaDtos.CriarCasoTesteRequest body
    ) {
        FormulaTestCase salvo = testingService.adicionarCasoDeTeste(
            code,
            version,
            body.description(),
            body.inputsSeguros(),
            body.expectedOutput(),
            body.expectedText()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(salvo);
    }

    @DeleteMapping("/{code}/versions/{version}/tests/{testId}")
    public ResponseEntity<Void> removerCasoDeTeste(
        @PathVariable("code") String code,
        @PathVariable("version") String version,
        @PathVariable("testId") String testId
    ) {
        testingService.removerCasoDeTeste(testId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{code}/versions/{version}/run-tests")
    public ResponseEntity<RelatorioTestes> executarTestes(
        @PathVariable("code") String code,
        @PathVariable("version") String version
    ) {
        return ResponseEntity.ok(testingService.executarTestesPorFormulaEVersao(code, version));
    }

    @PostMapping("/{code}/versions/{version}/publish")
    public ResponseEntity<FormulaVersion> publicarVersao(
        @PathVariable("code") String code,
        @PathVariable("version") String version,
        @RequestBody(required = false) FormulaDtos.PublicarVersaoRequest body
    ) {
        FormulaVersion versao = lifecycleService.obterVersao(code, version);
        String autor = body != null ? body.autorOuPadrao() : "sistema";
        return ResponseEntity.ok(lifecycleService.publicarVersao(versao.id(), autor));
    }

    // 4. Simulação Interativa e Meta

    @PostMapping("/{code}/versions/{version}/simulate")
    public ResponseEntity<FormulaDtos.SimulacaoResponse> simular(
        @PathVariable("code") String code,
        @PathVariable("version") String version,
        @RequestBody(required = false) FormulaDtos.SimularFormulaRequest body
    ) {
        ResultadoAvaliacao sim = executionService.simularValorComTrilha(
            code,
            version,
            body != null ? body.expression() : null,
            body != null ? body.inputsSeguros() : Map.of(),
            body != null ? body.politicaOpcional() : null
        );
        return ResponseEntity.ok(FormulaDtos.SimulacaoResponse.de(sim));
    }

    @PostMapping("/{code}/versions/{version}/target")
    public ResponseEntity<ResultadoMeta> calcularNotaNecessaria(
        @PathVariable("code") String code,
        @PathVariable("version") String version,
        @RequestBody FormulaDtos.CalcularMetaRequest body
    ) {
        ResultadoMeta meta = executionService.calcularNotaNecessaria(
            code,
            version,
            body.expression(),
            body.inputsSeguros(),
            body.targetVariable(),
            body.targetGrade(),
            body.min(),
            body.max(),
            body.politicaOpcional()
        );
        return ResponseEntity.ok(meta);
    }

    // 5. Execução Oficial em Produção

    @PostMapping("/{code}/execute")
    public ResponseEntity<FormulaDtos.ExecucaoFormulaResponse> executar(
        @PathVariable("code") String code,
        @RequestBody FormulaDtos.ExecutarFormulaRequest body
    ) {
        FormulaExecution exec = executionService.executar(
            code,
            body.version(),
            body.referenciaOuPadrao(),
            body.inputsSeguros()
        );
        return ResponseEntity.ok(FormulaDtos.ExecucaoFormulaResponse.de(exec));
    }

    @PostMapping("/{code}/execute-batch")
    public ResponseEntity<ResultadoLoteExecucao> executarLote(
        @PathVariable("code") String code,
        @RequestBody FormulaDtos.ExecutarLoteRequest body
    ) {
        ResultadoLoteExecucao res = executionService.executarLote(
            code,
            body.version(),
            body.itensDominio()
        );
        return ResponseEntity.ok(res);
    }
}
