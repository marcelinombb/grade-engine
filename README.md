# Grade Engine — Academic Formula Platform

Motor determinístico de cálculo e governança de fórmulas acadêmicas, composto por uma **DSL própria com precisão decimal (`BigDecimal`)**, uma **API REST em Spring Boot (Java 21)** e o **Formula Studio em Angular 20 (Signals First)**.

> **Demo Online (GitHub Pages):** [marcelinombb.github.io/grade-engine](https://marcelinombb.github.io/grade-engine/)  
> Funciona de forma autônoma no navegador (modo *client-side* com `localStorage`) ou conectado a qualquer instância do backend Spring Boot.

---

## Principais Recursos

- **Motor Determinístico (`BigDecimal`):** pipeline completo (*lexer → parser → AST → avaliador*) com arredondamento formal (`HALF_UP`, `HALF_EVEN`, `DOWN`, `CEILING`), cache de AST e proteção contra recursão abusiva (`PROFUNDIDADE_MAXIMA = 200`).
- **Governança de Fórmulas:** versionamento (`DRAFT`, `PUBLISHED`, `DEPRECATED`), dicionário de entradas (*schema* com limites `min..max`) e **Quality Gate** que exige 100% de aprovação na bateria de testes antes de publicar.
- **Formula Studio (Angular 20 Signals First):** editor DSL com validação instantânea, simulador interativo na mesma tela, suíte de testes, histórico de auditoria e guia interativo de receitas.

---

## Estrutura do Monorepo e Documentação

| Módulo / Documento | Descrição |
| :--- | :--- |
| **[`src/README.md`](src/README.md)** | Backend Spring Boot, Motor de Cálculo Java (`engine`), Governança (`formula`) e Endpoints REST (`api`) |
| **[`ENGINE_API.md`](ENGINE_API.md)** | Documentação completa da API pública do motor (`com.gradeengine.engine.*` e `validador.js`) com exemplos |
| **[`frontend/README.md`](frontend/README.md)** | Formula Studio em Angular 20 (Signals First), modo híbrido/offline e deploy no GitHub Pages |
| **[`API_SPECIFICATION.md`](API_SPECIFICATION.md)** | Especificação detalhada de contratos e payloads da API REST |
| **[`DECISOES_ARQUITETURAIS.md`](DECISOES_ARQUITETURAIS.md)** | Registro de decisões arquiteturais (ADRs 001–018) |
| **[`AGENTS.md`](AGENTS.md)** | Diretrizes de engenharia, paridade JS/Java e integridade do Test Harness |

---

## Quick Start

### Com Docker (Recomendado — sem instalar Java ou Node)

```bash
docker compose up --build
```

- **Formula Studio (Angular 20):** `http://localhost:4200`
- **API Spring Boot:** `http://localhost:8080/api/v1/formulas`

### Localmente (JDK 21+ e Node.js 20+)

```bash
# 1. Subir o Backend Spring Boot (porta 8080)
./mvnw spring-boot:run

# 2. Subir o Frontend Angular 20 (porta 4200)
cd frontend && npm install && npm start
```

### Executar Testes

```bash
# Testes unitários e de integração Java (85 testes)
./mvnw test

# Validação de sintaxe e avaliador JavaScript
node validador.js
```

---

## Resumo da Linguagem (DSL)

| Categoria | Sintaxe / Funções | Exemplo |
| :--- | :--- | :--- |
| **Aritméticos** | `+`, `-`, `*`, `/`, `( )` | `(P1 * 2 + P2 * 3) / 5` |
| **Comparadores** | `>`, `<`, `>=`, `<=`, `=`, `!` | `MEDIA(N1, N2) >= 6` |
| **Condicional** | `SE(cond, v, f)` *(alias: `IF`)* | `SE(MEDIA(N1, N2) >= 6, MEDIA(N1, N2), REC)` |
| **Agregação** | `MEDIA(...)`, `MIN(...)`, `MAX(...)` | `MAX(P1, SE_VAZIO(SUB, 0))` |
| **Nulos** | `SE_VAZIO(val, padrao)` | `SE_VAZIO(REC, 0)` |
| **Arredondamento** | `ARRED(val, casas)` *(alias: `ROUND`)* | `ARRED((P1 * 2 + P2 * 3 + TRAB) / 6, 2)` |

---

## Licença

Consulte o arquivo [LICENSE](LICENSE).
