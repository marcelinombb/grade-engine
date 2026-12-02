# Fórmulas de Aprovação e Situação Final (Saída Categórica)

> **Status:** Proposta / Especificação Futura (não implementada no código atual)  
> **Domínio:** Regras acadêmicas de fechamento de etapa, situação do aluno e conversão em conceitos/menções.

---

## 1. Visão Geral e Motivação

Na arquitetura atual do **Grade Engine**, toda fórmula produz exclusivamente um resultado numérico (`BigDecimal`). Isso atende com precisão às **Fórmulas de Etapa** (cálculo de `N1`, `N2`, `MEDIA_PARCIAL`, `MEDIA_FINAL`), mas deixa uma lacuna importante no fechamento acadêmico: **decidir a situação oficial do aluno** ou **converter notas em conceitos**.

### O problema atual
Para expressar reprovação por falta hoje, uma fórmula numérica precisa distorcer a nota final:

```text
SE FREQ < 75 ENTAO
  RETORNAR 0
SENAO
  RETORNAR media_final
FIM
```

Na prática escolar e universitária brasileira (conforme a LDB — frequência mínima de 75% e critérios regimentais de aprovação/exame), um estudante com média `8,5` e frequência `60%` **não fica com nota `0,0` no histórico** — ele mantém a nota `8,5` e recebe a situação **`REPROVADO_FALTA`**.

### Separação clara de responsabilidades

| Tipo de Fórmula | Responsabilidade | Entradas Típicas | Saída |
| :--- | :--- | :--- | :--- |
| **Fórmula de Etapa (Numérica)** | Apurar notas parciais, médias ponderadas, recuperação e exame | `P1`, `P2`, `TRAB`, `REC`, `EXAME` | `BigDecimal` (ex.: `7.5`) |
| **Fórmula de Aprovação / Situação (Categórica)** | Decidir status oficial ou conceito/menção final | `MEDIA_PARCIAL`, `EXAME`, `MEDIA_FINAL`, `FREQ` | Texto/Status (ex.: `"APROVADO"`, `"EXAME"`, `"REPROVADO_FALTA"`, `"MS"`) |

---

## 2. Estado Atual e Lacunas Mapeadas

Hoje o motor **não suporta retorno textual/status** em nenhuma camada da plataforma:

| Camada | Situação Atual | Lacuna para Saída Categórica |
| :--- | :--- | :--- |
| **DSL / Lexer / Parser** (Java & `validador.js`) | Reconhece apenas literais numéricos (`Numero`, `%`), variáveis, operadores e chamadas de função | Não há literal textual (`"APROVADO"`) na gramática nem nó `Expr.Texto` na AST |
| **Avaliador & Fachada** (`AvaliadorDecimal`, `GradeEngine`) | `avaliarDecimal` e `ResultadoSimulacao` assumem `BigDecimal` | Necessidade de tipo discriminado (`ValorFormula`: decimal ou texto) mantendo aritmética 100% em `BigDecimal` |
| **Domínio & Persistência** (`Formula`, `FormulaVersion`, `FormulaTestCase`, `FormulaExecution`) | `expectedOutput` e `outputValue` são `BigDecimal` | Falta metadado `outputType` (`NUMERIC` \| `CATEGORICAL`), catálogo opcional `allowedOutputs` e suporte a saída textual em testes e auditoria |
| **API REST** (`FormulaDtos`, `FormulaController`) | Contratos de simulação, execução e Test Harness esperam valores numéricos | DTOs precisam expor resultado tipado (número ou texto) e `outputType` sem quebrar fórmulas numéricas existentes |
| **Editor Visual Blockly** | Blocos de valor aceitam apenas `Number` (`ge_retornar` recebe `Number`) | Falta bloco de texto/status (`ge_status`) e adaptação de `ge_retornar` para aceitar `String`/`Status` em fórmulas categóricas |
| **Simulador, Test Harness & Shadow Run** | Exibem número formatado, comparam tolerância numérica e calculam meta numérica ("Quanto falta?") | Falta exibição de badges de status, igualdade exata de string nos testes, matriz de transição de status no Shadow Run e meta categórica |

---

## 3. Exemplos de Uso na DSL Proposta

### 3.1. Fechamento de Situação Semestral (Status)

Recebe os resultados já apurados pelas fórmulas de etapa (`MEDIA_PARCIAL`, `MEDIA_FINAL`) junto com `FREQ` e `EXAME`:

```text
// Regra oficial de situação semestral (Educação Superior)
SE FREQ < 75 ENTAO
  RETORNAR "REPROVADO_FALTA"
SENAO SE MEDIA_PARCIAL >= 7 ENTAO
  RETORNAR "APROVADO"
SENAO SE MEDIA_PARCIAL < 4 ENTAO
  RETORNAR "REPROVADO_NOTA"
SENAO SE ESTA_VAZIO(EXAME) ENTAO
  RETORNAR "EXAME"
SENAO SE MEDIA_FINAL >= 5 ENTAO
  RETORNAR "APROVADO"
SENAO
  RETORNAR "REPROVADO_NOTA"
FIM
```

> **Observação de domínio:** Ao decidir entre `"EXAME"` (ainda não fez a prova) e `"REPROVADO_NOTA"` (já fez o exame e tirou zero), `SE_VAZIO(EXAME, 0)` não basta porque confunde ausência de lançamento com nota `0,0`. Um predicado booleano `ESTA_VAZIO(EXAME)` resolve essa distinção com clareza.

### 3.2. Conversão em Menções / Conceitos (Universidades e Ensino Fundamental)

Padrão de menções (ex.: UnB / Institutos Federais — `SS`, `MS`, `MM`, `MI`, `II`, `SR`):

```text
SE FREQ < 75 ENTAO
  RETORNAR "SR"
SENAO SE MEDIA_FINAL >= 9 ENTAO
  RETORNAR "SS"
SENAO SE MEDIA_FINAL >= 7 ENTAO
  RETORNAR "MS"
SENAO SE MEDIA_FINAL >= 5 ENTAO
  RETORNAR "MM"
SENAO SE MEDIA_FINAL >= 3 ENTAO
  RETORNAR "MI"
SENAO
  RETORNAR "II"
FIM
```

Padrão por letras (`A`, `B`, `C`, `D`):

```text
SE MEDIA_FINAL >= 8.5 ENTAO
  RETORNAR "A"
SENAO SE MEDIA_FINAL >= 7.0 ENTAO
  RETORNAR "B"
SENAO SE MEDIA_FINAL >= 5.0 ENTAO
  RETORNAR "C"
SENAO
  RETORNAR "D"
FIM
```

### 3.3. Pipeline em 2 Estágios (Nota + Situação no Histórico)

1. **Etapa 1 — Fórmula Numérica (`MEDIA_FINAL`):** calcula a média final oficial em `BigDecimal` (ex.: `8.5`) sem zerar por falta.
2. **Etapa 2 — Fórmula Categórica (`SITUACAO_FINAL`):** recebe `{ MEDIA_PARCIAL, MEDIA_FINAL, EXAME, FREQ }` e retorna `"REPROVADO_FALTA"` (ou `"APROVADO"`).

Dessa forma, o sistema acadêmico registra os dois fatos corretos e auditáveis no boletim: **Nota `8,5`** e **Situação `REPROVADO_FALTA`**.

---

## 4. Arquitetura Proposta (Design Técnico)

### 4.1. Modelo de Valor no Motor (`ValorFormula`)
Em vez de substituir `BigDecimal` por `Object`, o motor deve adotar um tipo algébrico fechado (`sealed interface` em Java):

- `ValorDecimal(BigDecimal valor)` — preserva toda a precisão decimal e `PoliticaArredondamento`.
- `ValorTexto(String valor)` — representa status/conceitos imutáveis.

Operações aritméticas (`+`, `-`, `*`, `/`, `MEDIA`, `LIMITAR`, etc.) continuam operando **exclusivamente sobre `ValorDecimal`**; tentar somar ou comparar numericamente um `ValorTexto` deve falhar com `ErroDeCalculo` explícito.

### 4.2. Contrato de Saída da Fórmula (`Formula`)
Cada `Formula` (ou `FormulaVersion`) passa a declarar seu contrato:

- `outputType`: `NUMERIC` (padrão atual) ou `CATEGORICAL`.
- `allowedOutputs` *(opcional, recomendado para `CATEGORICAL`)*: lista controlada de valores aceitos (ex.: `["APROVADO", "EXAME", "REPROVADO_NOTA", "REPROVADO_FALTA"]`).

### 4.3. Validação Estática
Antes de salvar ou publicar uma fórmula:
1. Se `outputType == NUMERIC`, nenhum ramo pode retornar texto.
2. Se `outputType == CATEGORICAL`:
   - Todos os caminhos finais (`RETORNAR` ou expressão final) devem produzir texto.
   - Se `allowedOutputs` estiver preenchido, todo literal textual retornado deve pertencer à lista (evita erros silenciosos de digitação como `"APROVDO"`).
3. Não permitir misturar tipos incompatíveis nos ramos de um mesmo `SE / SENAO` (um ramo retornando número e outro retornando texto).

### 4.4. Paridade Obrigatória Java ↔ `validador.js`
Conforme regra do projeto (`AGENTS.md`), qualquer evolução em literais textuais, `ESTA_VAZIO(...)`, retorno categórico e validação estática deve ser implementada com **paridade estrita** entre o parser/avaliador Java e o `validador.js`, validada pela suíte `node --test validador.test.js`.

### 4.5. Experiência no Formula Studio & Blockly
- **Bloco `ge_status`:**
  - Quando a fórmula possui `allowedOutputs`, o bloco exibe um **dropdown tipado** com os status oficiais (ex.: `APROVADO`, `EXAME`, `REPROVADO_NOTA`, `REPROVADO_FALTA`) em vez de texto livre propenso a erro.
  - Quando `allowedOutputs` não está definido, permite campo de texto livre.
- **Adaptação de `ge_retornar`:** aceita conexão `Number` em fórmulas numéricas e `String`/`Status` em fórmulas categóricas.
- **Simulador ao Vivo & Passo a Passo:** exibe o status final em badge semântico (ex.: verde para `APROVADO`, âmbar para `EXAME`, vermelho para `REPROVADO_*`) mantendo a trilha passo a passo das condições avaliadas.
- **Test Harness & Shadow Run:**
  - Test cases de fórmulas categóricas comparam igualdade exata de string (`expectedStatus`).
  - Shadow Run entre versões exibe **matriz de mudança de situação** (ex.: quantos alunos mudaram de `EXAME` para `APROVADO`), muito mais expressiva pedagogicamente que apenas diferença de média.

---

## 5. Roadmap Sugerido em Fases

1. **Fase 1 — Motor, DSL e Paridade JS:**
   - Adicionar literal string (`"..."`) no `Lexer`, `Parser` e `validador.js`.
   - Introduzir `ValorFormula` (`ValorDecimal` | `ValorTexto`) no `AvaliadorDecimal` e `GradeEngine`.
   - Adicionar função booleana/predicado `ESTA_VAZIO(variavel)` para distinguir ausência de nota vs. nota `0`.
   - Cobrir com testes unitários Java e `validador.test.js`.
2. **Fase 2 — Domínio, Persistência e API REST:**
   - Adicionar `outputType` (`NUMERIC` | `CATEGORICAL`) e `allowedOutputs` no modelo de `Formula` / `FormulaVersion`.
   - Suportar saída textual em `FormulaTestCase`, `FormulaExecution`, `/simulate` e `/execute`.
3. **Fase 3 — Formula Studio (Blockly, Simulador e Auditoria):**
   - Criar bloco `ge_status` (dropdown/texto) e suporte em `ast-to-blockly.ts` / `dsl-code-generator.ts`.
   - Atualizar Simulador ao Vivo, Test Harness e Shadow Run para exibir status categóricos.
4. **Fase 4 — Análise de Meta Categórica *(opcional)*:**
   - Evoluir o analisador "Quanto falta?" para responder perguntas como *"Qual a menor nota no `EXAME` para atingir `APROVADO`?"*.

---

## 6. Decisões em Aberto (Para Definir Antes de Implementar)

1. **Fórmulas encadeadas vs. retorno composto:** manter fórmulas de etapa (numéricas) separadas das fórmulas de aprovação (categóricas) via pipeline, ou permitir também que uma única fórmula retorne um objeto `{ nota, situacao }`?
2. **Catálogo de status:** exigir `allowedOutputs` obrigatório em fórmulas categóricas ou deixá-lo opcional?
3. **Diferenciação de vazio vs. zero:** adotar função explícita `ESTA_VAZIO(EXAME)` na DSL e/ou permitir comparação direta `EXAME = VAZIO`?
