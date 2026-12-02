package com.gradeengine.platform;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gradeengine.formula.domain.FormulaExecution;
import com.gradeengine.formula.domain.TipoSaida;
import com.gradeengine.formula.infrastructure.persistence.FormulaExecutionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class FormulaPlatformIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private FormulaExecutionRepository executionRepository;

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
    void fluxoCompletoDeGovernancaETestes() throws Exception {
        // 1. Cadastrar Fórmula
        String payloadFormula = """
            {
              "code": "media_final_em",
              "name": "Média Final - Ensino Médio",
              "description": "Fechamento anual com recuperação",
              "category": "EDUCACAO_BASICA"
            }
            """;

        HttpResponse<String> respFormula = post(baseUrl, payloadFormula);
        assertEquals(201, respFormula.statusCode());
        JsonNode jsonFormula = mapper.readTree(respFormula.body());
        assertEquals("media_final_em", jsonFormula.get("code").asText());

        // 2. Criar Versão 1.0 (Rascunho)
        String payloadVersao = """
            {
              "version": "1.0",
              "expression": "SE(MEDIA(N1, N2) >= 6, MEDIA(N1, N2), SE_VAZIO(REC, 0))",
              "inputs_schema": {
                "N1": { "type": "DECIMAL", "min": 0.0, "max": 10.0, "required": true },
                "N2": { "type": "DECIMAL", "min": 0.0, "max": 10.0, "required": true },
                "REC": { "type": "DECIMAL", "min": 0.0, "max": 10.0, "required": false }
              },
              "rounding_policy": {
                "precision": 1,
                "mode": "HALF_UP"
              }
            }
            """;

        HttpResponse<String> respVersao = post(baseUrl + "/media_final_em/versions", payloadVersao);
        assertEquals(201, respVersao.statusCode(), "Erro ao criar versao: " + respVersao.body());
        JsonNode jsonVersao = mapper.readTree(respVersao.body());
        assertEquals("DRAFT", jsonVersao.get("status").asText());

        // 3. Validar Contrato Estático da Versão
        HttpResponse<String> respValida = post(baseUrl + "/media_final_em/versions/1.0/validate", "{}");
        assertEquals(200, respValida.statusCode());
        JsonNode jsonValida = mapper.readTree(respValida.body());
        assertTrue(jsonValida.get("valido").asBoolean());

        // 4. Tentar publicar SEM testes (deve falhar com 422 - Regra de Integridade do Harness)
        HttpResponse<String> respPubSemTestes = post(baseUrl + "/media_final_em/versions/1.0/publish", "{}");
        assertEquals(422, respPubSemTestes.statusCode());

        // 5. Cadastrar Casos de Teste
        String teste1 = """
            {
              "description": "Aprovado direto sem recuperacao",
              "inputs": { "N1": 7.0, "N2": 8.0 },
              "expected_output": 7.5
            }
            """;
        assertEquals(201, post(baseUrl + "/media_final_em/versions/1.0/tests", teste1).statusCode());

        String teste2 = """
            {
              "description": "Recuperacao aprovada",
              "inputs": { "N1": 4.0, "N2": 4.0, "REC": 6.5 },
              "expected_output": 6.5
            }
            """;
        assertEquals(201, post(baseUrl + "/media_final_em/versions/1.0/tests", teste2).statusCode());

        // 6. Rodar Casos de Teste (Test Harness)
        HttpResponse<String> respRun = post(baseUrl + "/media_final_em/versions/1.0/run-tests", "{}");
        assertEquals(200, respRun.statusCode());
        JsonNode jsonRun = mapper.readTree(respRun.body());
        assertTrue(jsonRun.get("todosPassaram").asBoolean());
        assertEquals(2, jsonRun.get("total").asInt());

        // 7. Publicar Versão Oficial
        HttpResponse<String> respPub = post(baseUrl + "/media_final_em/versions/1.0/publish", "{\"published_by\": \"coordenacao\"}");
        assertEquals(200, respPub.statusCode());
        JsonNode jsonPub = mapper.readTree(respPub.body());
        assertEquals("PUBLISHED", jsonPub.get("status").asText());

        // 8. Execução Individual em Produção (com registro de auditoria)
        String execPayload = """
            {
              "context_reference": "aluno_12345",
              "inputs": { "N1": 7.3, "N2": 8.2 }
            }
            """;
        HttpResponse<String> respExec = post(baseUrl + "/media_final_em/execute", execPayload);
        assertEquals(200, respExec.statusCode());
        JsonNode jsonExec = mapper.readTree(respExec.body());
        // (7.3 + 8.2)/2 = 7.75 -> HALF_UP 1 casa = 7.8
        assertEquals(7.8, jsonExec.get("result").asDouble());
        assertNotNull(jsonExec.get("execution_id").asText());

        // 9. Execução em Lote (Fechamento de Turma)
        String batchPayload = """
            {
              "items": [
                {
                  "context_reference": "aluno_01",
                  "inputs": { "N1": 6.0, "N2": 8.0 }
                },
                {
                  "context_reference": "aluno_02",
                  "inputs": { "N1": 3.0, "N2": 4.0, "REC": 7.0 }
                }
              ]
            }
            """;
        HttpResponse<String> respBatch = post(baseUrl + "/media_final_em/execute-batch", batchPayload);
        assertEquals(200, respBatch.statusCode());
        JsonNode jsonBatch = mapper.readTree(respBatch.body());
        assertEquals(2, jsonBatch.get("totalProcessado").asInt());
        assertEquals(2, jsonBatch.get("sucessos").asInt());
        assertEquals(0, jsonBatch.get("falhas").asInt());
    }

    @Test
    void atualizacaoVersaoESimulacaoDinamica() throws Exception {
        // Criar formula para teste
        post(baseUrl, """
            {
              "code": "dinamica_teste",
              "name": "Teste Dinamico",
              "description": "Teste",
              "category": "GERAL"
            }
            """);

        // Criar versao 1.0 com N1 e N2
        post(baseUrl + "/dinamica_teste/versions", """
            {
              "version": "1.0",
              "expression": "MEDIA(N1, N2)",
              "inputs_schema": {
                "N1": { "type": "DECIMAL", "min": 0, "max": 10, "required": true },
                "N2": { "type": "DECIMAL", "min": 0, "max": 10, "required": true }
              }
            }
            """);

        // 1. Simular com a expressao padrao da versao
        HttpResponse<String> respSimPadrao = post(baseUrl + "/dinamica_teste/versions/1.0/simulate", """
            {
              "inputs": { "N1": 6.0, "N2": 8.0 }
            }
            """);
        assertEquals(200, respSimPadrao.statusCode());
        JsonNode jsonSimPadrao = mapper.readTree(respSimPadrao.body());
        assertEquals(7.0, jsonSimPadrao.get("result").asDouble());

        // 2. Simular com expressao dinamica enviada do editor
        HttpResponse<String> respSimDinamica = post(baseUrl + "/dinamica_teste/versions/1.0/simulate", """
            {
              "expression": "N1 * 2 + N2",
              "inputs": { "N1": 6.0, "N2": 8.0 }
            }
            """);
        assertEquals(200, respSimDinamica.statusCode());
        JsonNode jsonSimDinamica = mapper.readTree(respSimDinamica.body());
        assertEquals(20.0, jsonSimDinamica.get("result").asDouble());

        // 3. Atualizar versao via PUT (removendo N2 e adicionando PESO)
        HttpResponse<String> respPut = put(baseUrl + "/dinamica_teste/versions/1.0", """
            {
              "expression": "N1 * PESO",
              "inputs_schema": {
                "N1": { "type": "DECIMAL", "min": 0, "max": 10, "required": true },
                "PESO": { "type": "DECIMAL", "min": 1, "max": 5, "required": true }
              }
            }
            """);
        assertEquals(200, respPut.statusCode());
        JsonNode jsonPut = mapper.readTree(respPut.body());
        assertEquals("N1 * PESO", jsonPut.get("expression").asText());
        assertFalse(jsonPut.get("inputsSchema").has("N2"), "N2 deve ter sido removido do schema");
        assertTrue(jsonPut.get("inputsSchema").has("PESO"), "PESO deve existir no schema");

        // 4. Verificar Passo a Passo (steps) e Analise de Meta (/target)
        HttpResponse<String> respTrace = post(baseUrl + "/MEDIA_ANUAL/versions/1.0/simulate", """
            {
              "inputs": { "N1": 4.0, "N2": 4.0, "REC": 8.0 }
            }
            """);
        assertEquals(200, respTrace.statusCode());
        JsonNode jsonTrace = mapper.readTree(respTrace.body());
        assertEquals(6.0, jsonTrace.get("result").asDouble());
        assertTrue(jsonTrace.has("steps") && jsonTrace.get("steps").size() >= 3);

        HttpResponse<String> respTarget = post(baseUrl + "/MEDIA_ANUAL/versions/1.0/target", """
            {
              "inputs": { "N1": 4.0, "N2": 4.0, "REC": 0.0 },
              "target_variable": "REC",
              "target_grade": 6.0
            }
            """);
        assertEquals(200, respTarget.statusCode());
        JsonNode jsonTarget = mapper.readTree(respTarget.body());
        assertTrue(jsonTarget.get("alcancavel").asBoolean());
        assertEquals(7.9, jsonTarget.get("notaNecessaria").asDouble());
    }

    @Test
    void fluxoPontaAPontaDeFormulaCategoricaComAuditoria() throws Exception {
        String codigo = "situacao_e2e_audit";
        assertEquals(201, post(baseUrl, """
            {
              "code": "situacao_e2e_audit",
              "name": "Situação Final E2E",
              "description": "Teste ponta a ponta categórico",
              "category": "EDUCACAO_BASICA"
            }
            """).statusCode());

        HttpResponse<String> respVersao = post(baseUrl + "/" + codigo + "/versions", """
            {
              "version": "1.0",
              "output_type": "CATEGORICAL",
              "allowed_outputs": ["APROVADO", "EXAME", "REPROVADO_NOTA", "REPROVADO_FALTA"],
              "expression": "DEFINIR media = MEDIA(N1, N2)\\nSE FREQ < 75 ENTAO\\n  RETORNAR \\"REPROVADO_FALTA\\"\\nSENAO SE media >= 7 ENTAO\\n  RETORNAR \\"APROVADO\\"\\nSENAO SE media >= 4 ENTAO\\n  RETORNAR \\"EXAME\\"\\nSENAO\\n  RETORNAR \\"REPROVADO_NOTA\\"\\nFIM",
              "inputs_schema": {
                "N1": { "type": "DECIMAL", "min": 0, "max": 10, "required": true },
                "N2": { "type": "DECIMAL", "min": 0, "max": 10, "required": true },
                "FREQ": { "type": "DECIMAL", "min": 0, "max": 100, "required": true }
              }
            }
            """);
        assertEquals(201, respVersao.statusCode(), respVersao.body());
        JsonNode jsonVersao = mapper.readTree(respVersao.body());
        assertEquals("CATEGORICAL", jsonVersao.get("outputType").asText());

        assertEquals(200, post(baseUrl + "/" + codigo + "/versions/1.0/validate", "{}").statusCode());

        assertEquals(201, post(baseUrl + "/" + codigo + "/versions/1.0/tests", """
            {
              "description": "Reprovado por falta com média alta",
              "inputs": { "N1": 9.0, "N2": 9.0, "FREQ": 60.0 },
              "expected_text": "REPROVADO_FALTA"
            }
            """).statusCode());
        assertEquals(201, post(baseUrl + "/" + codigo + "/versions/1.0/tests", """
            {
              "description": "Aprovado por média e frequência",
              "inputs": { "N1": 8.0, "N2": 7.0, "FREQ": 85.0 },
              "expected_text": "APROVADO"
            }
            """).statusCode());

        HttpResponse<String> respRun = post(baseUrl + "/" + codigo + "/versions/1.0/run-tests", "{}");
        assertEquals(200, respRun.statusCode());
        assertTrue(mapper.readTree(respRun.body()).get("todosPassaram").asBoolean());

        HttpResponse<String> respPub = post(baseUrl + "/" + codigo + "/versions/1.0/publish", "{\"published_by\": \"e2e\"}");
        assertEquals(200, respPub.statusCode());
        assertEquals("PUBLISHED", mapper.readTree(respPub.body()).get("status").asText());

        HttpResponse<String> respSim = post(baseUrl + "/" + codigo + "/versions/1.0/simulate", """
            { "inputs": { "N1": 9.0, "N2": 9.0, "FREQ": 60.0 } }
            """);
        assertEquals(200, respSim.statusCode());
        JsonNode jsonSim = mapper.readTree(respSim.body());
        assertTrue(jsonSim.get("result").isNull());
        assertEquals("CATEGORICAL", jsonSim.get("resultType").asText());
        assertEquals("REPROVADO_FALTA", jsonSim.get("resultText").asText());

        HttpResponse<String> respExec = post(baseUrl + "/" + codigo + "/execute", """
            {
              "context_reference": "aluno_e2e_falta",
              "inputs": { "N1": 9.0, "N2": 9.0, "FREQ": 60.0 }
            }
            """);
        assertEquals(200, respExec.statusCode());
        JsonNode jsonExec = mapper.readTree(respExec.body());
        assertTrue(jsonExec.get("result").isNull());
        assertEquals("CATEGORICAL", jsonExec.get("resultType").asText());
        assertEquals("REPROVADO_FALTA", jsonExec.get("resultText").asText());

        String execId = jsonExec.get("execution_id").asText();
        FormulaExecution auditada = executionRepository.buscarPorId(execId).orElseThrow();
        assertEquals(TipoSaida.CATEGORICAL, auditada.resultType());
        assertEquals(null, auditada.result());
        assertEquals("REPROVADO_FALTA", auditada.resultText());

        HttpResponse<String> respBatch = post(baseUrl + "/" + codigo + "/execute-batch", """
            {
              "items": [
                { "context_reference": "b1", "inputs": { "N1": 8.0, "N2": 8.0, "FREQ": 90.0 } },
                { "context_reference": "b2", "inputs": { "N1": 5.0, "N2": 5.0, "FREQ": 80.0 } }
              ]
            }
            """);
        assertEquals(200, respBatch.statusCode());
        JsonNode jsonBatch = mapper.readTree(respBatch.body());
        assertEquals(2, jsonBatch.get("sucessos").asInt());
        assertEquals("APROVADO", jsonBatch.get("itens").get(0).get("resultText").asText());
        assertEquals("EXAME", jsonBatch.get("itens").get(1).get("resultText").asText());
    }

    private HttpResponse<String> post(String uri, String body) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create(uri))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build();
        return client.send(req, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> put(String uri, String body) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create(uri))
            .header("Content-Type", "application/json")
            .PUT(HttpRequest.BodyPublishers.ofString(body))
            .build();
        return client.send(req, HttpResponse.BodyHandlers.ofString());
    }
}
