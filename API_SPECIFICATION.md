# Especificação da API REST
## Academic Formula Platform — v1

Esta especificação define os contratos HTTP para integração do **Formula Studio** (gestão, edição, testes e publicação) e do **ERP Acadêmico** (execução e auditoria).

---

### Autenticação e Multi-tenancy

* **Header de Autenticação:** `Authorization: Bearer <token>`
* **Header de Identificação do Tenant:** `X-Tenant-ID: <uuid>`
  * Fórmulas oficiais do sistema (templates) possuem `tenant_id = null` e são acessíveis em modo somente-leitura por qualquer tenant.

---

## 1. Gestão de Fórmulas

### `POST /api/v1/formulas`
Cria o registro principal de uma fórmula (sem versão associada inicialmente).

**Request Body:**
```json
{
  "code": "media_final_em",
  "name": "Média Final - Ensino Médio",
  "description": "Cálculo de fechamento anual com recuperação",
  "category": "EDUCACAO_BASICA"
}
```

**Response `201 Created`:**
```json
{
  "id": "e6a4b5d2-8f91-4c12-98ab-3f5c71b901a1",
  "tenant_id": "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d",
  "code": "media_final_em",
  "name": "Média Final - Ensino Médio",
  "category": "EDUCACAO_BASICA",
  "created_at": "2026-11-29T12:00:00Z"
}
```

---

### `POST /api/v1/formulas/templates/{templateId}/clone`
Clona um modelo de fórmula oficial do sistema para o tenant autenticado.

**Response `201 Created`:** Retorna a nova fórmula do tenant com `origin_template_id = {templateId}`.

---

## 2. Versões e Ciclo de Vida (`Formula Studio`)

### `POST /api/v1/formulas/{code}/versions`
Cria um novo rascunho de versão (`DRAFT`).

**Request Body:**
```json
{
  "version": "1.0",
  "expression": "SE(MEDIA(N1, N2) >= 6, MEDIA(N1, N2), MEDIA(N1, N2, REC))",
  "inputs_schema": {
    "N1": { "type": "DECIMAL", "min": 0.0, "max": 10.0, "required": true, "description": "Nota do 1º Semestre" },
    "N2": { "type": "DECIMAL", "min": 0.0, "max": 10.0, "required": true, "description": "Nota do 2º Semestre" },
    "REC": { "type": "DECIMAL", "min": 0.0, "max": 10.0, "required": false, "description": "Nota da Recuperação Anual" }
  },
  "rounding_policy": {
    "precision": 1,
    "mode": "HALF_UP"
  },
  "output_type": "NUMERIC",
  "allowed_outputs": []
}
```

Para fórmulas categóricas, informe `"output_type": "CATEGORICAL"` e opcionalmente o catálogo `"allowed_outputs": ["APROVADO", "EXAME", "REPROVADO_NOTA", "REPROVADO_FALTA"]`. Quando `output_type` é omitido, o padrão é `"NUMERIC"`.

**Response `201 Created`:**
```json
{
  "id": "b3f79021-3920-4b92-91f8-08192a83e012",
  "formula_code": "media_final_em",
  "version": "1.0",
  "status": "DRAFT",
  "created_at": "2026-11-29T12:05:00Z"
}
```

---

### `PUT /api/v1/formulas/{code}/versions/{version}`
Atualiza os dados de uma versão em `DRAFT`.
* *Regra de Negócio:* Se a versão já estiver `PUBLISHED` ou `DEPRECATED`, retorna `409 Conflict`.

---

### `POST /api/v1/formulas/{code}/versions/{version}/validate`
Realiza validação estática no **Formula Validator** cruzando a AST da expressão com o `inputs_schema`.

**Response `200 OK` (Válido):**
```json
{
  "valid": true,
  "identifiers_detected": ["N1", "N2", "REC"],
  "warnings": [
    "Variável 'REC' é opcional mas não possui valor default definido na expressão"
  ],
  "errors": []
}
```

**Response `422 Unprocessable Entity` (Erros de Validação):**
```json
{
  "valid": false,
  "errors": [
    {
      "code": "UNDECLARED_VARIABLE",
      "message": "Variável 'N3' encontrada na expressão mas não declarada no inputs_schema",
      "position": 18
    }
  ]
}
```

---

## 3. Casos de Teste (`Formula Testing`)

### `POST /api/v1/formulas/{code}/versions/{version}/tests`
Cadastra um caso de teste para a versão.

**Request Body (Numérico):**
```json
{
  "description": "Aluno aprovado sem recuperação",
  "inputs": {
    "N1": 7.0,
    "N2": 8.0
  },
  "expected_output": 7.5
}
```

**Request Body (Categórico — comparação exata case-sensitive):**
```json
{
  "description": "Reprovado por falta mesmo com média alta",
  "inputs": {
    "N1": 9.0,
    "N2": 9.0,
    "FREQ": 60.0
  },
  "expected_text": "REPROVADO_FALTA"
}
```
*(Exatamente um entre `expected_output` e `expected_text` deve ser informado, compatível com o `output_type` da versão).*

---

### `POST /api/v1/formulas/{code}/versions/{version}/run-tests`
Executa toda a suíte de testes cadastrada usando o **Calculation Engine** determinístico.

**Response `200 OK`:**
```json
{
  "todosPassaram": true,
  "total": 2,
  "passou": 2,
  "falhou": 0,
  "itens": [
    {
      "testId": "test-uuid-1",
      "descricao": "Aluno aprovado sem recuperação",
      "passou": true,
      "esperado": 7.5,
      "obtido": 7.5,
      "esperadoTexto": null,
      "obtidoTexto": null,
      "mensagemErro": null
    },
    {
      "testId": "test-uuid-2",
      "descricao": "Reprovado por falta mesmo com média alta",
      "passou": true,
      "esperado": null,
      "obtido": null,
      "esperadoTexto": "REPROVADO_FALTA",
      "obtidoTexto": "REPROVADO_FALTA",
      "mensagemErro": null
    }
  ]
}
```

---

## 4. Publicação e Governança

### `POST /api/v1/formulas/{code}/versions/{version}/publish`
Promove uma versão para `PUBLISHED`.
* *Pré-requisitos:*
  1. Validação estática sem erros.
  2. Mínimo de 1 caso de teste cadastrado.
  3. 100% dos testes aprovados na última execução.
* *Efeito:* Torna a versão **imutável**.

**Response `200 OK`:**
```json
{
  "formula_code": "media_final_em",
  "version": "1.0",
  "status": "PUBLISHED",
  "published_at": "2026-11-29T12:30:00Z",
  "published_by": "coordenacao@escola.com.br"
}
```

---

## 5. Execução em Produção (`ERP Acadêmico`)

### `POST /api/v1/formulas/{code}/execute`
Calcula a nota de um aluno individualmente e grava o log de auditoria.

**Request Body:**
```json
{
  "version": "1.0", 
  "context_reference": "matricula_2026_0042",
  "inputs": {
    "N1": 7.3,
    "N2": 8.5
  }
}
```
*(Se `version` for omitido, a plataforma utiliza a versão `PUBLISHED` mais recente).*

**Response `200 OK` (Numérica):**
```json
{
  "execution_id": "9d1f8a7c-4321-4fbb-91bc-34a819b5c001",
  "formula_code": "media_final_em",
  "version_used": "1.0",
  "result": 7.9,
  "resultType": "NUMERIC",
  "resultText": null,
  "executed_at": "2026-11-29T12:35:00Z"
}
```

**Response `200 OK` (Categórica):**
```json
{
  "execution_id": "2c8d1e4a-1122-4abb-99cc-10a20b30c401",
  "formula_code": "SITUACAO_SEMESTRAL",
  "version_used": "1.0",
  "result": null,
  "resultType": "CATEGORICAL",
  "resultText": "REPROVADO_FALTA",
  "executed_at": "2026-12-02T19:00:00Z"
}
```

---

### `POST /api/v1/formulas/{code}/execute-batch`
Execução otimizada em lote para fechamento de turma ou diário de classe.

**Request Body:**
```json
{
  "version": "1.0",
  "items": [
    {
      "context_reference": "aluno_1",
      "inputs": { "N1": 7.0, "N2": 8.0 }
    },
    {
      "context_reference": "aluno_2",
      "inputs": { "N1": 5.0, "N2": 4.5, "REC": 6.5 }
    }
  ]
}
```

**Response `200 OK`:**
```json
{
  "formulaCode": "media_final_em",
  "versionUsed": "1.0",
  "totalProcessado": 2,
  "sucessos": 2,
  "falhas": 0,
  "itens": [
    {
      "contextReference": "aluno_1",
      "sucesso": true,
      "resultado": 7.5,
      "resultType": "NUMERIC",
      "resultText": null,
      "executionId": "exec-uuid-1",
      "erro": null
    },
    {
      "contextReference": "aluno_2",
      "sucesso": true,
      "resultado": null,
      "resultType": "CATEGORICAL",
      "resultText": "APROVADO",
      "executionId": "exec-uuid-2",
      "erro": null
    }
  ]
}
```

---

### `POST /api/v1/formulas/{code}/versions/{version}/simulate`
Simula cálculos ad-hoc diretamente no Studio sem gravar registro na tabela de auditoria de produção.

**Response `200 OK` (Numérica):**
```json
{
  "result": 7.5,
  "resultType": "NUMERIC",
  "resultText": null,
  "steps": []
}
```

**Response `200 OK` (Categórica):**
```json
{
  "result": null,
  "resultType": "CATEGORICAL",
  "resultText": "REPROVADO_FALTA",
  "steps": [
    {
      "expressao": "Condição: FREQ < 75",
      "resultado": "VERDADEIRO → ramo verdadeiro",
      "tipo": "CONDICAO"
    },
    {
      "expressao": "Retorno",
      "resultado": "\"REPROVADO_FALTA\"",
      "tipo": "RETORNO"
    }
  ]
}
```
