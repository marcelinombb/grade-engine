package com.gradeengine.platform;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gradeengine.engine.interpreter.PoliticaArredondamento;
import com.gradeengine.formula.domain.DefinicaoInput;
import com.gradeengine.formula.domain.FormulaExecution;
import com.gradeengine.formula.domain.FormulaTestCase;
import com.gradeengine.formula.domain.FormulaVersion;
import com.gradeengine.formula.domain.StatusVersao;
import com.gradeengine.formula.domain.TipoSaida;
import com.gradeengine.formula.infrastructure.persistence.FormulaVersionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class FormulaCategoricalDomainAndApiTest {

    @LocalServerPort
    private int port;

    @Autowired
    private FormulaVersionRepository versionRepository;

    private HttpClient client;
    private ObjectMapper mapper;
    private String baseUrl;

    @BeforeEach
    void setup() {
        baseUrl = "http://localhost:" + port + "/api/v1/formulas";
        client = HttpClient.newHttpClient();
        mapper = new ObjectMapper();
    }

    @Test
    void dominioFormulaVersionTestCaseEExecutionPreservamInvariantes() {
        // Versão legada sem outputType explícito é tratada como NUMERIC
        FormulaVersion legada = new FormulaVersion(
            "id-1", "COD", "1.0", "MEDIA(N1, N2)",
            Map.of(), PoliticaArredondamento.padrao(), StatusVersao.DRAFT,
            null, null, null, null, null
        );
        assertEquals(TipoSaida.NUMERIC, legada.outputType());
        assertEquals(List.of(), legada.allowedOutputs());

        // Atualização e publicação preservam outputType e allowedOutputs
        FormulaVersion cat = FormulaVersion.criarRascunho(
            "SIT", "1.0", "RETORNAR \"APROVADO\"", Map.of(), PoliticaArredondamento.padrao(),
            TipoSaida.CATEGORICAL, List.of("APROVADO", "REPROVADO")
        );
        FormulaVersion catAtualizada = cat.atualizar("RETORNAR \"REPROVADO\"", null, null);
        assertEquals(TipoSaida.CATEGORICAL, catAtualizada.outputType());
        assertEquals(List.of("APROVADO", "REPROVADO"), catAtualizada.allowedOutputs());
        assertEquals(TipoSaida.CATEGORICAL, catAtualizada.publicar("admin").outputType());

        // Invariante XOR em FormulaTestCase e FormulaExecution
        assertThrows(IllegalArgumentException.class, () ->
            new FormulaTestCase("1", "v1", "ambos", Map.of(), BigDecimal.ONE, "APROVADO", null, null)
        );
        assertThrows(IllegalArgumentException.class, () ->
            new FormulaTestCase("1", "v1", "nenhum", Map.of(), null, null, null, null)
        );
        assertThrows(IllegalArgumentException.class, () ->
            new FormulaExecution("1", "F", "1.0", "ref", Map.of(), BigDecimal.ONE, "APROVADO", null)
        );
    }

    @Test
    void persistenciaJpaSalvaEReleOutputTypeECatalogo() {
        FormulaVersion salva = versionRepository.salvar(FormulaVersion.criarRascunho(
            "PERSIST_CAT_TEST",
            "1.0",
            "SE FREQ < 75 ENTAO RETORNAR \"REPROVADO_FALTA\" SENAO RETORNAR \"APROVADO\" FIM",
            Map.of("FREQ", new DefinicaoInput("FREQ", "DECIMAL", BigDecimal.ZERO, new BigDecimal("100"), true, "")),
            PoliticaArredondamento.padrao(),
            TipoSaida.CATEGORICAL,
            List.of("APROVADO", "REPROVADO_FALTA")
        ));

        FormulaVersion relida = versionRepository.buscarPorId(salva.id()).orElseThrow();
        assertEquals(TipoSaida.CATEGORICAL, relida.outputType());
        assertEquals(List.of("APROVADO", "REPROVADO_FALTA"), relida.allowedOutputs());
    }

    @Test
    void demoDataInitializerListaSituacaoSemestral() throws Exception {
        HttpResponse<String> resp = get(baseUrl);
        assertEquals(200, resp.statusCode());
        JsonNode lista = mapper.readTree(resp.body());
        boolean encontrou = false;
        for (JsonNode item : lista) {
            if ("SITUACAO_SEMESTRAL".equals(item.get("code").asText())) {
                encontrou = true;
                break;
            }
        }
        assertTrue(encontrou, "SITUACAO_SEMESTRAL deve estar listada na inicialização");

        HttpResponse<String> respSim = post(baseUrl + "/SITUACAO_SEMESTRAL/versions/1.0/simulate", """
            { "inputs": { "N1": 9.0, "N2": 9.0, "FREQ": 60.0 } }
            """);
        assertEquals(200, respSim.statusCode());
        JsonNode jsonSim = mapper.readTree(respSim.body());
        assertTrue(jsonSim.get("result").isNull());
        assertEquals("CATEGORICAL", jsonSim.get("resultType").asText());
        assertEquals("REPROVADO_FALTA", jsonSim.get("resultText").asText());
    }

    @Test
    void validacaoContratoRejeitaInconsistenciasELiteralForaDoCatalogo() throws Exception {
        post(baseUrl, """
            { "code": "cat_validacao", "name": "Cat Validacao", "category": "GERAL" }
            """);

        // 1. Declaração CATEGORICAL com expressão numérica
        post(baseUrl + "/cat_validacao/versions", """
            {
              "version": "1.0",
              "expression": "MEDIA(N1, N2)",
              "output_type": "CATEGORICAL",
              "inputs_schema": {
                "N1": { "type": "DECIMAL", "min": 0, "max": 10, "required": true },
                "N2": { "type": "DECIMAL", "min": 0, "max": 10, "required": true }
              }
            }
            """);
        HttpResponse<String> val1 = post(baseUrl + "/cat_validacao/versions/1.0/validate", "{}");
        assertEquals(422, val1.statusCode());
        assertFalse(mapper.readTree(val1.body()).get("valido").asBoolean());

        // 2. Declaração NUMERIC com retorno textual
        post(baseUrl + "/cat_validacao/versions", """
            {
              "version": "2.0",
              "expression": "RETORNAR \\"APROVADO\\"",
              "output_type": "NUMERIC",
              "inputs_schema": {}
            }
            """);
        assertEquals(422, post(baseUrl + "/cat_validacao/versions/2.0/validate", "{}").statusCode());

        // 3. Literal fora do catálogo bloqueia validação e publicação
        post(baseUrl + "/cat_validacao/versions", """
            {
              "version": "3.0",
              "expression": "SE FREQ < 75 ENTAO RETORNAR \\"APROVDO\\" SENAO RETORNAR \\"APROVADO\\" FIM",
              "output_type": "CATEGORICAL",
              "allowed_outputs": ["APROVADO", "REPROVADO_FALTA"],
              "inputs_schema": {
                "FREQ": { "type": "DECIMAL", "min": 0, "max": 100, "required": true }
              }
            }
            """);
        HttpResponse<String> val3 = post(baseUrl + "/cat_validacao/versions/3.0/validate", "{}");
        assertEquals(422, val3.statusCode());
        assertTrue(val3.body().contains("APROVDO"));
        assertEquals(422, post(baseUrl + "/cat_validacao/versions/3.0/publish", "{}").statusCode());

        // 4. Sem catálogo declarado não restringe literais
        post(baseUrl + "/cat_validacao/versions", """
            {
              "version": "4.0",
              "expression": "RETORNAR \\"QUALQUER_STATUS\\"",
              "output_type": "CATEGORICAL",
              "inputs_schema": {}
            }
            """);
        assertEquals(200, post(baseUrl + "/cat_validacao/versions/4.0/validate", "{}").statusCode());
    }

    @Test
    void testHarnessCategoricoCaseSensitiveEExpectativaIncompativel() throws Exception {
        post(baseUrl, """
            { "code": "cat_test_case", "name": "Cat Test Case", "category": "GERAL" }
            """);
        post(baseUrl + "/cat_test_case/versions", """
            {
              "version": "1.0",
              "expression": "SE FREQ < 75 ENTAO RETORNAR \\"REPROVADO_FALTA\\" SENAO RETORNAR \\"APROVADO\\" FIM",
              "output_type": "CATEGORICAL",
              "inputs_schema": {
                "FREQ": { "type": "DECIMAL", "min": 0, "max": 100, "required": true }
              }
            }
            """);

        // Expectativa numérica em versão categórica deve ser recusada (400)
        HttpResponse<String> respIncomp = post(baseUrl + "/cat_test_case/versions/1.0/tests", """
            {
              "description": "Incompatível",
              "inputs": { "FREQ": 80 },
              "expected_output": 10.0
            }
            """);
        assertEquals(400, respIncomp.statusCode());

        // Expectativa com caixa errada ("Aprovado" vs "APROVADO") deve falhar no run-tests
        post(baseUrl + "/cat_test_case/versions/1.0/tests", """
            {
              "description": "Caixa divergente",
              "inputs": { "FREQ": 80 },
              "expected_text": "Aprovado"
            }
            """);
        HttpResponse<String> runResp = post(baseUrl + "/cat_test_case/versions/1.0/run-tests", "{}");
        assertEquals(200, runResp.statusCode());
        JsonNode runJson = mapper.readTree(runResp.body());
        assertFalse(runJson.get("todosPassaram").asBoolean());
        assertEquals("Aprovado", runJson.get("itens").get(0).get("esperadoTexto").asText());
        assertEquals("APROVADO", runJson.get("itens").get(0).get("obtidoTexto").asText());
    }

    private HttpResponse<String> get(String uri) throws Exception {
        HttpRequest req = HttpRequest.newBuilder().uri(URI.create(uri)).GET().build();
        return client.send(req, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String uri, String body) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create(uri))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build();
        return client.send(req, HttpResponse.BodyHandlers.ofString());
    }
}
