package com.gradeengine.platform;

import com.gradeengine.api.*;
import com.gradeengine.engine.ast.*;
import com.gradeengine.engine.functions.*;
import com.gradeengine.engine.interpreter.*;
import com.gradeengine.engine.io.*;
import com.gradeengine.engine.lexer.*;
import com.gradeengine.engine.parser.*;
import com.gradeengine.engine.validator.*;
import com.gradeengine.formula.application.*;
import com.gradeengine.formula.config.*;
import com.gradeengine.formula.domain.*;
import com.gradeengine.formula.infrastructure.persistence.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class FormulaPlatformIntegrationTest {

    @LocalServerPort
    private int port;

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
              "expression": "SE(MEDIA(N1, N2) >= 6, MEDIA(N1, N2), COALESCE(REC, 0))",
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

        // 4. Verificar Memorial de Calculo (steps) e Analise de Meta (/target)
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
