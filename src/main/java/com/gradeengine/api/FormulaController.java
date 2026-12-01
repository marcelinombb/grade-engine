package com.gradeengine.api;

import com.gradeengine.engine.interpreter.PoliticaArredondamento;
import com.gradeengine.engine.interpreter.ResultadoMeta;
import com.gradeengine.engine.interpreter.ResultadoSimulacao;
import com.gradeengine.formula.application.FormulaExecutionService;
import com.gradeengine.formula.application.FormulaLifecycleService;
import com.gradeengine.formula.application.FormulaTestingService;
import com.gradeengine.formula.application.FormulaValidatorService;
import com.gradeengine.formula.application.RelatorioTestes;
import com.gradeengine.formula.application.ResultadoLoteExecucao;
import com.gradeengine.formula.application.ResultadoValidacaoContrato;
import com.gradeengine.formula.domain.DefinicaoInput;
import com.gradeengine.formula.domain.Formula;
import com.gradeengine.formula.domain.FormulaExecution;
import com.gradeengine.formula.domain.FormulaTestCase;
import com.gradeengine.formula.domain.FormulaVersion;
import com.gradeengine.formula.infrastructure.persistence.FormulaRepository;
import com.gradeengine.formula.infrastructure.persistence.FormulaTestCaseRepository;
import com.gradeengine.formula.infrastructure.persistence.FormulaVersionRepository;

import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@RestController
@CrossOrigin(origins = "*")
@RequestMapping("/api/v1/formulas")
@Tag(name = "Fórmulas Acadêmicas", description = "Gestão de fórmulas, versões, Test Harness, simulação com memorial, análise de meta e execução oficial")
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
        String expressao = body.has("expression") ? body.get("expression").asText() : "";
        JsonNode schemaNode = body.has("inputs_schema") ? body.get("inputs_schema") : body.get("inputsSchema");
        Map<String, DefinicaoInput> schema = parseSchema(schemaNode);
        JsonNode rpNode = body.has("rounding_policy") ? body.get("rounding_policy") : body.get("roundingPolicy");
        PoliticaArredondamento politica = parseRoundingPolicy(rpNode);

        Optional<FormulaVersion> existente = versionRepo.buscarPorFormulaEVersao(code, versaoStr);
        if (existente.isPresent()) {
            if (!existente.get().status().isImutavel()) {
                FormulaVersion atualizada = lifecycleService.atualizarVersao(existente.get().id(), expressao, schema, politica);
                return ResponseEntity.ok(atualizada);
            }
            throw new IllegalArgumentException("A versão " + versaoStr + " já existe e está imutável.");
        }

        FormulaVersion versao = lifecycleService.criarVersao(code, versaoStr, expressao, schema, politica);
        return ResponseEntity.status(HttpStatus.CREATED).body(versao);
    }

    @PutMapping("/{code}/versions/{version}")
    public ResponseEntity<FormulaVersion> atualizarVersao(
        @PathVariable("code") String code,
        @PathVariable("version") String version,
        @RequestBody JsonNode body
    ) {
        FormulaVersion versao = versionRepo.buscarPorFormulaEVersao(code, version)
            .orElseThrow(() -> new IllegalArgumentException("Versão não encontrada: " + version));

        String expressao = body.has("expression") ? body.get("expression").asText() : versao.expression();
        JsonNode schemaNode = body.has("inputs_schema") ? body.get("inputs_schema") : body.get("inputsSchema");
        Map<String, DefinicaoInput> schema = schemaNode != null ? parseSchema(schemaNode) : versao.inputsSchema();
        JsonNode rpNode = body.has("rounding_policy") ? body.get("rounding_policy") : body.get("roundingPolicy");
        PoliticaArredondamento politica = rpNode != null ? parseRoundingPolicy(rpNode) : versao.roundingPolicy();

        FormulaVersion atualizada = lifecycleService.atualizarVersao(versao.id(), expressao, schema, politica);
        return ResponseEntity.ok(atualizada);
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
        Map<String, BigDecimal> inputs = parseInputs(body != null ? body.get("inputs") : null);
        String expressao = body != null && body.has("expression") ? body.get("expression").asText() : null;
        JsonNode rpNode = body != null ? (body.has("rounding_policy") ? body.get("rounding_policy") : body.get("roundingPolicy")) : null;
        PoliticaArredondamento politica = rpNode != null ? parseRoundingPolicy(rpNode) : null;

        ResultadoSimulacao sim = executionService.simularComTrilha(code, version, expressao, inputs, politica);
        return ResponseEntity.ok(Map.of(
            "result", sim.resultado(),
            "steps", sim.passos()
        ));
    }

    @PostMapping("/{code}/versions/{version}/target")
    public ResponseEntity<ResultadoMeta> calcularNotaNecessaria(
        @PathVariable("code") String code,
        @PathVariable("version") String version,
        @RequestBody JsonNode body
    ) {
        Map<String, BigDecimal> inputs = parseInputs(body != null ? body.get("inputs") : null);
        String expressao = body != null && body.has("expression") ? body.get("expression").asText() : null;
        String targetVar = body != null && body.has("target_variable") ? body.get("target_variable").asText() : null;
        BigDecimal targetGrade = body != null && body.has("target_grade") ? new BigDecimal(body.get("target_grade").asText()) : null;
        BigDecimal min = body != null && body.has("min") && !body.get("min").isNull() ? new BigDecimal(body.get("min").asText()) : null;
        BigDecimal max = body != null && body.has("max") && !body.get("max").isNull() ? new BigDecimal(body.get("max").asText()) : null;
        JsonNode rpNode = body != null ? (body.has("rounding_policy") ? body.get("rounding_policy") : body.get("roundingPolicy")) : null;
        PoliticaArredondamento politica = rpNode != null ? parseRoundingPolicy(rpNode) : null;

        ResultadoMeta meta = executionService.calcularNotaNecessaria(
            code, version, expressao, inputs, targetVar, targetGrade, min, max, politica
        );
        return ResponseEntity.ok(meta);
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
                String tipo = item.has("type") ? item.get("type").asText() : (item.has("tipo") ? item.get("tipo").asText() : "DECIMAL");
                BigDecimal min = item.has("min") ? new BigDecimal(item.get("min").asText()) : BigDecimal.ZERO;
                BigDecimal max = item.has("max") ? new BigDecimal(item.get("max").asText()) : BigDecimal.TEN;
                boolean req = item.has("required") ? item.get("required").asBoolean() : (item.has("obrigatorio") ? item.get("obrigatorio").asBoolean() : true);
                String desc = item.has("description") ? item.get("description").asText() : (item.has("descricao") ? item.get("descricao").asText() : "");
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
