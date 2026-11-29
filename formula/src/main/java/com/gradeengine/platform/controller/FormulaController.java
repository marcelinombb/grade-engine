package com.gradeengine.platform.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.gradeengine.PoliticaArredondamento;
import com.gradeengine.platform.domain.DefinicaoInput;
import com.gradeengine.platform.domain.Formula;
import com.gradeengine.platform.domain.FormulaExecution;
import com.gradeengine.platform.domain.FormulaTestCase;
import com.gradeengine.platform.domain.FormulaVersion;
import com.gradeengine.platform.repository.FormulaRepository;
import com.gradeengine.platform.repository.FormulaTestCaseRepository;
import com.gradeengine.platform.repository.FormulaVersionRepository;
import com.gradeengine.platform.service.FormulaExecutionService;
import com.gradeengine.platform.service.FormulaLifecycleService;
import com.gradeengine.platform.service.FormulaTestingService;
import com.gradeengine.platform.service.FormulaValidatorService;
import com.gradeengine.platform.service.RelatorioTestes;
import com.gradeengine.platform.service.ResultadoLoteExecucao;
import com.gradeengine.platform.service.ResultadoValidacaoContrato;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@RestController
@CrossOrigin(origins = "*")
@RequestMapping("/api/v1/formulas")
public class FormulaController {

    private final FormulaRepository formulaRepo;
    private final FormulaVersionRepository versionRepo;
    private final FormulaTestCaseRepository testCaseRepo;
    private final FormulaLifecycleService lifecycleService;
    private final FormulaValidatorService validatorService;
    private final FormulaTestingService testingService;
    private final FormulaExecutionService executionService;

    public FormulaController(
        FormulaRepository formulaRepo,
        FormulaVersionRepository versionRepo,
        FormulaTestCaseRepository testCaseRepo,
        FormulaLifecycleService lifecycleService,
        FormulaValidatorService validatorService,
        FormulaTestingService testingService,
        FormulaExecutionService executionService
    ) {
        this.formulaRepo = formulaRepo;
        this.versionRepo = versionRepo;
        this.testCaseRepo = testCaseRepo;
        this.lifecycleService = lifecycleService;
        this.validatorService = validatorService;
        this.testingService = testingService;
        this.executionService = executionService;
    }

    // 1. Gestão de Fórmulas

    @PostMapping
    public ResponseEntity<Formula> criarFormula(@RequestBody JsonNode body) {
        String code = body.get("code").asText();
        String name = body.get("name").asText();
        String description = body.has("description") ? body.get("description").asText() : "";
        String category = body.has("category") ? body.get("category").asText() : "GERAL";

        Formula criada = lifecycleService.criarFormula(code, name, description, category);
        return ResponseEntity.status(HttpStatus.CREATED).body(criada);
    }

    @GetMapping
    public ResponseEntity<Collection<Formula>> listarFormulas() {
        return ResponseEntity.ok(formulaRepo.listarTodas());
    }

    @GetMapping("/{code}")
    public ResponseEntity<Formula> obterFormula(@PathVariable("code") String code) {
        return formulaRepo.buscarPorCodigo(code)
            .map(ResponseEntity::ok)
            .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).build());
    }

    // 2. Versões e Ciclo de Vida

    @GetMapping("/{code}/versions")
    public ResponseEntity<List<FormulaVersion>> listarVersoes(@PathVariable("code") String code) {
        return ResponseEntity.ok(versionRepo.listarPorFormula(code));
    }

    @PostMapping("/{code}/versions")
    public ResponseEntity<FormulaVersion> criarVersao(
        @PathVariable("code") String code,
        @RequestBody JsonNode body
    ) {
        String versaoStr = body.get("version").asText();
        String expressao = body.get("expression").asText();
        Map<String, DefinicaoInput> schema = parseSchema(body.get("inputs_schema"));
        PoliticaArredondamento politica = parseRoundingPolicy(body.get("rounding_policy"));

        FormulaVersion versao = lifecycleService.criarVersao(code, versaoStr, expressao, schema, politica);
        return ResponseEntity.status(HttpStatus.CREATED).body(versao);
    }

    @GetMapping("/{code}/versions/{version}")
    public ResponseEntity<FormulaVersion> obterVersao(
        @PathVariable("code") String code,
        @PathVariable("version") String version
    ) {
        FormulaVersion versao = versionRepo.buscarPorFormulaEVersao(code, version)
            .orElseThrow(() -> new IllegalArgumentException("Versão não encontrada: " + version));
        return ResponseEntity.ok(versao);
    }

    @PostMapping("/{code}/versions/{version}/validate")
    public ResponseEntity<ResultadoValidacaoContrato> validarVersao(
        @PathVariable("code") String code,
        @PathVariable("version") String version
    ) {
        FormulaVersion versao = versionRepo.buscarPorFormulaEVersao(code, version)
            .orElseThrow(() -> new IllegalArgumentException("Versão não encontrada: " + version));

        ResultadoValidacaoContrato res = validatorService.validar(versao);
        return ResponseEntity.status(res.valido() ? HttpStatus.OK : HttpStatus.UNPROCESSABLE_ENTITY).body(res);
    }

    @GetMapping("/{code}/versions/{version}/tests")
    public ResponseEntity<List<FormulaTestCase>> listarTestes(
        @PathVariable("code") String code,
        @PathVariable("version") String version
    ) {
        FormulaVersion versao = versionRepo.buscarPorFormulaEVersao(code, version)
            .orElseThrow(() -> new IllegalArgumentException("Versão não encontrada: " + version));
        return ResponseEntity.ok(testCaseRepo.listarPorVersao(versao.id()));
    }

    @PostMapping("/{code}/versions/{version}/tests")
    public ResponseEntity<FormulaTestCase> adicionarCasoDeTeste(
        @PathVariable("code") String code,
        @PathVariable("version") String version,
        @RequestBody JsonNode body
    ) {
        FormulaVersion versao = versionRepo.buscarPorFormulaEVersao(code, version)
            .orElseThrow(() -> new IllegalArgumentException("Versão não encontrada: " + version));

        String desc = body.get("description").asText();
        BigDecimal exp = new BigDecimal(body.get("expected_output").asText());
        Map<String, BigDecimal> inputs = parseInputs(body.get("inputs"));

        FormulaTestCase salvo = testCaseRepo.salvar(FormulaTestCase.criar(versao.id(), desc, inputs, exp));
        return ResponseEntity.status(HttpStatus.CREATED).body(salvo);
    }

    @DeleteMapping("/{code}/versions/{version}/tests/{testId}")
    public ResponseEntity<Void> removerCasoDeTeste(
        @PathVariable("code") String code,
        @PathVariable("version") String version,
        @PathVariable("testId") String testId
    ) {
        testCaseRepo.deletar(testId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{code}/versions/{version}/run-tests")
    public ResponseEntity<RelatorioTestes> executarTestes(
        @PathVariable("code") String code,
        @PathVariable("version") String version
    ) {
        FormulaVersion versao = versionRepo.buscarPorFormulaEVersao(code, version)
            .orElseThrow(() -> new IllegalArgumentException("Versão não encontrada: " + version));

        RelatorioTestes relatorio = testingService.executarTestesDaVersao(versao.id());
        return ResponseEntity.ok(relatorio);
    }

    @PostMapping("/{code}/versions/{version}/publish")
    public ResponseEntity<FormulaVersion> publicarVersao(
        @PathVariable("code") String code,
        @PathVariable("version") String version,
        @RequestBody(required = false) JsonNode body
    ) {
        FormulaVersion versao = versionRepo.buscarPorFormulaEVersao(code, version)
            .orElseThrow(() -> new IllegalArgumentException("Versão não encontrada: " + version));

        String autor = body != null && body.has("published_by") ? body.get("published_by").asText() : "sistema";
        FormulaVersion publicada = lifecycleService.publicarVersao(versao.id(), autor);
        return ResponseEntity.ok(publicada);
    }

    @PostMapping("/{code}/versions/{version}/simulate")
    public ResponseEntity<Map<String, Object>> simular(
        @PathVariable("code") String code,
        @PathVariable("version") String version,
        @RequestBody JsonNode body
    ) {
        Map<String, BigDecimal> inputs = parseInputs(body.get("inputs"));
        BigDecimal resultado = executionService.simular(code, version, inputs);
        return ResponseEntity.ok(Map.of("result", resultado));
    }

    // 3. Execução em Produção

    @PostMapping("/{code}/execute")
    public ResponseEntity<Map<String, Object>> executar(
        @PathVariable("code") String code,
        @RequestBody JsonNode body
    ) {
        String version = body.has("version") ? body.get("version").asText() : null;
        String ref = body.has("context_reference") ? body.get("context_reference").asText() : "sem_referencia";
        Map<String, BigDecimal> inputs = parseInputs(body.get("inputs"));

        FormulaExecution exec = executionService.executar(code, version, ref, inputs);
        Map<String, Object> resp = Map.of(
            "execution_id", exec.id(),
            "formula_code", exec.formulaCode(),
            "version_used", exec.versionUsed(),
            "result", exec.result(),
            "executed_at", exec.executedAt()
        );
        return ResponseEntity.ok(resp);
    }

    @PostMapping("/{code}/execute-batch")
    public ResponseEntity<ResultadoLoteExecucao> executarLote(
        @PathVariable("code") String code,
        @RequestBody JsonNode body
    ) {
        String version = body.has("version") ? body.get("version").asText() : null;
        List<ResultadoLoteExecucao.ItemEntradaLote> itens = new ArrayList<>();

        if (body.has("items")) {
            for (JsonNode itemNode : body.get("items")) {
                String ref = itemNode.has("context_reference") ? itemNode.get("context_reference").asText() : "";
                Map<String, BigDecimal> inputs = parseInputs(itemNode.get("inputs"));
                itens.add(new ResultadoLoteExecucao.ItemEntradaLote(ref, inputs));
            }
        }

        ResultadoLoteExecucao res = executionService.executarLote(code, version, itens);
        return ResponseEntity.ok(res);
    }

    // Handlers de Exceção

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleBadRequest(IllegalArgumentException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, String>> handleUnprocessable(IllegalStateException e) {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(Map.of("error", e.getMessage()));
    }

    // Utilitários de parsing

    private Map<String, BigDecimal> parseInputs(JsonNode node) {
        Map<String, BigDecimal> map = new HashMap<>();
        if (node != null && node.isObject()) {
            Iterator<String> fieldNames = node.fieldNames();
            while (fieldNames.hasNext()) {
                String key = fieldNames.next();
                map.put(key, new BigDecimal(node.get(key).asText()));
            }
        }
        return map;
    }

    private Map<String, DefinicaoInput> parseSchema(JsonNode node) {
        Map<String, DefinicaoInput> map = new HashMap<>();
        if (node != null && node.isObject()) {
            Iterator<String> fieldNames = node.fieldNames();
            while (fieldNames.hasNext()) {
                String key = fieldNames.next();
                JsonNode item = node.get(key);
                String tipo = item.has("type") ? item.get("type").asText() : "DECIMAL";
                BigDecimal min = item.has("min") ? new BigDecimal(item.get("min").asText()) : BigDecimal.ZERO;
                BigDecimal max = item.has("max") ? new BigDecimal(item.get("max").asText()) : BigDecimal.TEN;
                boolean req = !item.has("required") || item.get("required").asBoolean();
                String desc = item.has("description") ? item.get("description").asText() : "";
                map.put(key, new DefinicaoInput(key, tipo, min, max, req, desc));
            }
        }
        return map;
    }

    private PoliticaArredondamento parseRoundingPolicy(JsonNode node) {
        if (node == null || !node.isObject()) {
            return PoliticaArredondamento.padrao();
        }
        int precision = node.has("precision") ? node.get("precision").asInt() : 1;
        RoundingMode mode = RoundingMode.HALF_UP;
        if (node.has("mode")) {
            mode = RoundingMode.valueOf(node.get("mode").asText());
        }
        return new PoliticaArredondamento(precision, mode);
    }
}
