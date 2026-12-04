# Backend & API — Academic Formula Platform (Java 21 / Spring Boot)

Núcleo determinístico de avaliação de fórmulas acadêmicas e plataforma de governança exposta via API REST em um único artefato JAR (`com.gradeengine:academic-formula-platform`).

---

## Arquitetura de Pacotes

```text
src/main/java/com/gradeengine/
├── engine/
│   ├── lexer/          # Tokenização da DSL
│   ├── parser/         # Parser recursivo descendente (limite de 200 níveis)
│   ├── ast/            # Nós da Árvore Sintática Abstrata
│   ├── validator/      # Validação sintática e extração de variáveis
│   ├── interpreter/    # GradeEngine, AvaliadorDecimal (BigDecimal), PoliticaArredondamento
│   ├── functions/      # Catálogo OCP (MEDIA, SE, MIN, MAX, SE_VAZIO, ROUND/ARRED, SOMA, LIMITAR, MEDIA_MAIORES)
│   └── io/             # Leitores CSV/JSON e avaliação em lote
├── formula/
│   ├── domain/         # Formula, FormulaVersion, DefinicaoInput, FormulaTestCase, FormulaExecution
│   ├── application/    # Lifecycle, Validation, Testing (Harness) e Execution Services
│   ├── infrastructure/ # Repositórios em memória
│   └── config/         # DemoDataInitializer (carga inicial de demonstração)
└── api/
    └── FormulaController.java  # Endpoints REST (/api/v1/formulas)
```

---

## Executando e Testando

**Pré-requisitos:** JDK 21+ (Maven Wrapper `./mvnw` incluso).

```bash
# Iniciar a API Spring Boot na porta 8080
./mvnw spring-boot:run

# Rodar todos os testes unitários e de integração
./mvnw test

# Gerar o JAR executável
./mvnw package
```

Ao iniciar, a aplicação carrega automaticamente duas fórmulas de demonstração (`MEDIA_ANUAL` e `MEDIA_PONDERADA_GRADUACAO`) no banco **H2** (via contratos de repositório Spring Data JPA).

- **Swagger UI (OpenAPI):** `http://localhost:8080/swagger-ui.html`
- **H2 Console:** `http://localhost:8080/h2-console` (`jdbc:h2:mem:gradeengine`, usuário `sa`, senha vazia)

---

## Endpoints Principais (`/api/v1/formulas`)

| Método | Rota | Descrição |
| :--- | :--- | :--- |
| `GET` | `/api/v1/formulas` | Lista todas as fórmulas cadastradas |
| `POST` | `/api/v1/formulas` | Cria uma nova fórmula |
| `GET` | `/api/v1/formulas/{code}/versions` | Lista versões de uma fórmula |
| `POST` | `/api/v1/formulas/{code}/versions` | Cria nova versão (ou atualiza se já existir em `DRAFT`) |
| `PUT` | `/api/v1/formulas/{code}/versions/{version}` | Atualiza expressão, schema e arredondamento de um `DRAFT` |
| `POST` | `/api/v1/formulas/{code}/versions/{version}/validate` | Valida sintaxe e contrato de variáveis do schema |
| `GET` / `POST` | `/api/v1/formulas/{code}/versions/{version}/tests` | Lista ou adiciona casos de teste |
| `POST` | `/api/v1/formulas/{code}/versions/{version}/run-tests` | Executa a bateria de testes (Test Harness) |
| `POST` | `/api/v1/formulas/{code}/versions/{version}/publish` | Publica a versão (bloqueada se algum teste falhar) |
| `POST` | `/api/v1/formulas/{code}/versions/{version}/simulate` | Simula cálculo (aceita `expression` e `rounding_policy` dinâmicos) |
| `POST` | `/api/v1/formulas/{code}/execute` | Execução oficial de versão `PUBLISHED` com trilha de auditoria |
| `POST` | `/api/v1/formulas/{code}/execute-batch` | Fechamento em lote para múltiplos alunos |

> Para payloads completos e códigos de retorno, consulte [`API_SPECIFICATION.md`](../API_SPECIFICATION.md).

### Exemplo Rápido (`curl`)

```bash
# Simulação dinâmica com expressão em edição
curl -X POST http://localhost:8080/api/v1/formulas/MEDIA_ANUAL/versions/1.0/simulate \
  -H "Content-Type: application/json" \
  -d '{
    "expression": "SE(MEDIA(N1, N2) >= 6, MEDIA(N1, N2), SE_VAZIO(REC, 0))",
    "inputs": { "N1": 4.0, "N2": 5.0, "REC": 7.5 },
    "rounding_policy": { "precision": 1, "mode": "HALF_UP" }
  }'
```

---

## Uso Direto do Motor em Java (`GradeEngine`)

> Para a referência completa da API pública (`GradeEngine`, `ContextoDeCalculo`, `PoliticaArredondamento`, `ValorFormula`, `ExpressionBuilder`, leitores CSV/JSON, catálogo de funções, extensibilidade OCP e paridade com `validador.js`), consulte [`ENGINE_API.md`](../ENGINE_API.md).

```java
GradeEngine engine = new GradeEngine();

PoliticaArredondamento politica = new PoliticaArredondamento(1, RoundingMode.HALF_UP);
ContextoDeCalculo contexto = ContextoDeCalculo.deDecimais(Map.of(
    "N1", new BigDecimal("7.3"),
    "N2", new BigDecimal("8.2")
));

BigDecimal notaFinal = engine.avaliarDecimal("MEDIA(N1, N2)", contexto, politica); // 7.8
```

### Garantias do Motor
- **Determinismo Absoluto:** funções puras, sem I/O ou dependência de relógio durante a avaliação.
- **Precisão Decimal:** cálculos oficiais sempre em `BigDecimal` com `PoliticaArredondamento` explícita.
- **Extensibilidade (OCP):** novas funções implementam `Funcao` em `com.gradeengine.engine.functions` e são registradas no `CatalogoDeFuncoes`.
- **Proteção contra DoS:** limite de 200 níveis de aninhamento e cache de AST reaproveitado entre execuções.
