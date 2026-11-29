package com.gradeengine.platform.api;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.gradeengine.PoliticaArredondamento;
import com.gradeengine.platform.domain.DefinicaoInput;
import com.gradeengine.platform.domain.Formula;
import com.gradeengine.platform.domain.FormulaExecution;
import com.gradeengine.platform.domain.FormulaTestCase;
import com.gradeengine.platform.domain.FormulaVersion;
import com.gradeengine.platform.repository.FormulaExecutionRepository;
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
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Servidor HTTP REST leve para a Academic Formula Platform (PoC).
 */
public class FormulaPlatformServer {

    private final HttpServer server;
    private final ObjectMapper mapper;

    private final FormulaRepository formulaRepo;
    private final FormulaVersionRepository versionRepo;
    private final FormulaTestCaseRepository testCaseRepo;
    private final FormulaExecutionRepository executionRepo;

    private final FormulaValidatorService validatorService;
    private final FormulaTestingService testingService;
    private final FormulaLifecycleService lifecycleService;
    private final FormulaExecutionService executionService;

    public FormulaPlatformServer(int port) throws IOException {
        this.mapper = new ObjectMapper();
        this.mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

        this.formulaRepo = new FormulaRepository();
        this.versionRepo = new FormulaVersionRepository();
        this.testCaseRepo = new FormulaTestCaseRepository();
        this.executionRepo = new FormulaExecutionRepository();

        this.validatorService = new FormulaValidatorService(null);
        this.testingService = new FormulaTestingService(testCaseRepo, versionRepo, null);
        this.lifecycleService = new FormulaLifecycleService(formulaRepo, versionRepo, validatorService, testingService);
        this.executionService = new FormulaExecutionService(executionRepo, versionRepo, null);

        this.server = HttpServer.create(new InetSocketAddress(port), 0);
        configurarRotas();
    }

    public void start() {
        server.start();
    }

    public void stop() {
        server.stop(0);
    }

    public int getPort() {
        return server.getAddress().getPort();
    }

    public FormulaLifecycleService lifecycleService() { return lifecycleService; }
    public FormulaTestingService testingService() { return testingService; }
    public FormulaExecutionService executionService() { return executionService; }
    public FormulaTestCaseRepository testCaseRepo() { return testCaseRepo; }
    public FormulaVersionRepository versionRepo() { return versionRepo; }
    public FormulaRepository formulaRepo() { return formulaRepo; }

    private void configurarRotas() {
        server.createContext("/api/v1/formulas", this::handleFormulas);
    }

    private void handleFormulas(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod();

        try {
            // POST /api/v1/formulas
            if (path.equals("/api/v1/formulas") && method.equalsIgnoreCase("POST")) {
                JsonNode body = lerJson(exchange);
                Formula criada = lifecycleService.criarFormula(
                    body.get("code").asText(),
                    body.get("name").asText(),
                    body.has("description") ? body.get("description").asText() : "",
                    body.has("category") ? body.get("category").asText() : "GERAL"
                );
                responderJson(exchange, 201, criada);
                return;
            }

            // GET /api/v1/formulas
            if (path.equals("/api/v1/formulas") && method.equalsIgnoreCase("GET")) {
                responderJson(exchange, 200, formulaRepo.listarTodas());
                return;
            }

            String[] partes = path.split("/");
            // Formatos esperados:
            // /api/v1/formulas/{code}/execute -> partes[4] = {code}, partes[5] = execute
            // /api/v1/formulas/{code}/execute-batch -> partes[4] = {code}, partes[5] = execute-batch
            // /api/v1/formulas/{code}/versions -> partes[4] = {code}, partes[5] = versions
            // /api/v1/formulas/{code}/versions/{version}/...

            if (partes.length >= 6) {
                String code = partes[4];
                String subRecurso = partes[5];

                if (subRecurso.equals("execute") && method.equalsIgnoreCase("POST")) {
                    handleExecute(exchange, code);
                    return;
                }

                if (subRecurso.equals("execute-batch") && method.equalsIgnoreCase("POST")) {
                    handleExecuteBatch(exchange, code);
                    return;
                }

                if (subRecurso.equals("versions")) {
                    handleVersions(exchange, code, partes);
                    return;
                }
            }

            responderErro(exchange, 404, "Rota não encontrada: " + path);
        } catch (IllegalArgumentException e) {
            responderErro(exchange, 400, e.getMessage());
        } catch (IllegalStateException e) {
            responderErro(exchange, 422, e.getMessage());
        } catch (Exception e) {
            responderErro(exchange, 500, "Erro interno do servidor: " + e.getMessage());
        }
    }

    private void handleExecute(HttpExchange exchange, String code) throws IOException {
        JsonNode body = lerJson(exchange);
        String version = body.has("version") ? body.get("version").asText() : null;
        String ref = body.has("context_reference") ? body.get("context_reference").asText() : "sem_referencia";

        Map<String, BigDecimal> inputs = parseInputs(body.get("inputs"));
        FormulaExecution exec = executionService.executar(code, version, ref, inputs);

        Map<String, Object> resp = Map.of(
            "execution_id", exec.id(),
            "formula_code", exec.formulaCode(),
            "version_used", exec.versionUsed(),
            "result", exec.result(),
            "executed_at", exec.executedAt().toString()
        );
        responderJson(exchange, 200, resp);
    }

    private void handleExecuteBatch(HttpExchange exchange, String code) throws IOException {
        JsonNode body = lerJson(exchange);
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
        responderJson(exchange, 200, res);
    }

    private void handleVersions(HttpExchange exchange, String code, String[] partes) throws IOException {
        String method = exchange.getRequestMethod();

        // POST /api/v1/formulas/{code}/versions
        if (partes.length == 6 && method.equalsIgnoreCase("POST")) {
            JsonNode body = lerJson(exchange);
            String versaoStr = body.get("version").asText();
            String expressao = body.get("expression").asText();

            Map<String, DefinicaoInput> schema = parseSchema(body.get("inputs_schema"));
            PoliticaArredondamento politica = parseRoundingPolicy(body.get("rounding_policy"));

            FormulaVersion versao = lifecycleService.criarVersao(code, versaoStr, expressao, schema, politica);
            responderJson(exchange, 201, versao);
            return;
        }

        if (partes.length >= 7) {
            String versionStr = partes[6];

            // Ação específica: /api/v1/formulas/{code}/versions/{version}/{acao}
            if (partes.length >= 8) {
                String acao = partes[7];
                FormulaVersion versao = versionRepo.buscarPorFormulaEVersao(code, versionStr)
                    .orElseThrow(() -> new IllegalArgumentException("Versão não encontrada: " + versionStr));

                if (acao.equals("validate") && method.equalsIgnoreCase("POST")) {
                    ResultadoValidacaoContrato validacao = validatorService.validar(versao);
                    responderJson(exchange, validacao.valido() ? 200 : 422, validacao);
                    return;
                }

                if (acao.equals("tests") && method.equalsIgnoreCase("POST")) {
                    JsonNode body = lerJson(exchange);
                    String desc = body.get("description").asText();
                    BigDecimal exp = new BigDecimal(body.get("expected_output").asText());
                    Map<String, BigDecimal> inputs = parseInputs(body.get("inputs"));

                    FormulaTestCase testCase = testCaseRepo.salvar(FormulaTestCase.criar(versao.id(), desc, inputs, exp));
                    responderJson(exchange, 201, testCase);
                    return;
                }

                if (acao.equals("run-tests") && method.equalsIgnoreCase("POST")) {
                    RelatorioTestes relatorio = testingService.executarTestesDaVersao(versao.id());
                    responderJson(exchange, 200, relatorio);
                    return;
                }

                if (acao.equals("publish") && method.equalsIgnoreCase("POST")) {
                    JsonNode body = lerJson(exchange);
                    String autor = body != null && body.has("published_by") ? body.get("published_by").asText() : "sistema";
                    FormulaVersion publicada = lifecycleService.publicarVersao(versao.id(), autor);
                    responderJson(exchange, 200, publicada);
                    return;
                }

                if (acao.equals("simulate") && method.equalsIgnoreCase("POST")) {
                    JsonNode body = lerJson(exchange);
                    Map<String, BigDecimal> inputs = parseInputs(body.get("inputs"));
                    BigDecimal resultado = executionService.simular(code, versionStr, inputs);
                    responderJson(exchange, 200, Map.of("result", resultado));
                    return;
                }
            }

            // GET /api/v1/formulas/{code}/versions/{version}
            if (partes.length == 7 && method.equalsIgnoreCase("GET")) {
                FormulaVersion versao = versionRepo.buscarPorFormulaEVersao(code, versionStr)
                    .orElseThrow(() -> new IllegalArgumentException("Versão não encontrada: " + versionStr));
                responderJson(exchange, 200, versao);
                return;
            }
        }

        responderErro(exchange, 404, "Sub-recurso de versão não encontrado.");
    }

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

    private JsonNode lerJson(HttpExchange exchange) throws IOException {
        InputStream is = exchange.getRequestBody();
        byte[] bytes = is.readAllBytes();
        if (bytes.length == 0) return mapper.createObjectNode();
        return mapper.readTree(bytes);
    }

    private void responderJson(HttpExchange exchange, int status, Object obj) throws IOException {
        byte[] bytes = mapper.writeValueAsBytes(obj);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private void responderErro(HttpExchange exchange, int status, String mensagem) throws IOException {
        responderJson(exchange, status, Map.of("error", mensagem));
    }
}
