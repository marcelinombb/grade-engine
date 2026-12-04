# Documentação da API Pública — Grade Engine (`com.gradeengine.engine`)

Referência completa da API pública do motor determinístico de cálculo de notas (**Calculation Engine**) em Java 21 e de sua contraparte JavaScript (`validador.js`).

> **Escopo:** Este documento cobre a biblioteca embarcada do motor (`com.gradeengine.engine.*` e `validador.js`). Para os endpoints HTTP da plataforma de governança, consulte [`API_SPECIFICATION.md`](API_SPECIFICATION.md).

---

## Sumário

1. [Visão Geral, Instalação e Garantias](#1-visão-geral-instalação-e-garantias)
2. [Guia Rápido (Quick Start)](#2-guia-rápido-quick-start)
3. [Fachada Principal: `GradeEngine`](#3-fachada-principal-gradeengine)
4. [Contexto de Cálculo e Política de Arredondamento](#4-contexto-de-cálculo-e-política-de-arredondamento)
5. [Resultados Tipados e Trilha Explicativa](#5-resultados-tipados-e-trilha-explicativa)
6. [Validação Estática e Inferência de Tipos](#6-validação-estática-e-inferência-de-tipos)
7. [API Fluente estilo `exp4j`: `ExpressionBuilder` e `Expression`](#7-api-fluente-estilo-exp4j-expressionbuilder-e-expression)
8. [Processamento em Lote e Leitores CSV/JSON](#8-processamento-em-lote-e-leitores-csvjson)
9. [Catálogo de Funções Nativas e Extensibilidade (OCP)](#9-catálogo-de-funções-nativas-e-extensibilidade-ocp)
10. [Referência da Linguagem (DSL)](#10-referência-da-linguagem-dsl)
11. [Hierarquia de Exceções e Tratamento de Erros](#11-hierarquia-de-exceções-e-tratamento-de-erros)
12. [API de Baixo Nível (Lexer, Parser, AST e Avaliadores)](#12-api-de-baixo-nível-lexer-parser-ast-e-avaliadores)
13. [API Pública JavaScript (`validador.js`)](#13-api-pública-javascript-validadorjs)

---

## 1. Visão Geral, Instalação e Garantias

### Coordenadas e Requisitos

* **GroupId:** `com.gradeengine`
* **ArtifactId:** `academic-formula-platform`
* **Versão atual:** `0.1.0`
* **Java mínimo:** JDK 21 (`<java.version>21</java.version>`)
* **Pacote raiz do motor:** `com.gradeengine.engine`

### Garantias do Motor

| Garantia | Como é implementada |
| :--- | :--- |
| **Determinismo absoluto** | Funções puras, sem I/O de disco/rede e sem dependência de relógio. Mesma fórmula + mesma entrada = exatamente o mesmo resultado. |
| **Precisão decimal** | Cálculos oficiais em `BigDecimal`, usando `MathContext.DECIMAL64` em divisões e `PoliticaArredondamento` explícita na saída final. |
| **Saída numérica e categórica** | Suporte nativo a resultados numéricos (`BigDecimal`) e textuais (`"APROVADO"`, `"REPROVADO_FALTA"`, `"SS"`) via `ValorFormula`, com inferência estática de tipo (`TipoValor`). |
| **Cache de AST thread-safe** | `GradeEngine` parseia e valida tipos uma única vez por texto de fórmula, mantendo a AST em `ConcurrentHashMap`. |
| **Proteção contra DoS** | Limite rígido de aninhamento (`PROFUNDIDADE_MAXIMA = 200` níveis) no `Parser`, evitando `StackOverflowError`. |
| **Extensibilidade (OCP)** | Novas funções implementam a interface `Funcao` e são registradas em `CatalogoDeFuncoes` sem alterar lexer, parser ou avaliadores. |

### Mapa de Pacotes Públicos

```text
com.gradeengine.engine
├── interpreter   # GradeEngine, ContextoDeCalculo, PoliticaArredondamento, ValorFormula,
│                 # ResultadoAvaliacao, ResultadoSimulacao, PassoDeCalculo, ResultadoMeta,
│                 # AvaliadorDecimal, AvaliadorFormula, AvaliadorCondicao, ErroDoMotor, ErroDeCalculo
├── validator     # InferidorDeTipo, ResultadoValidacao, TipoValor
├── functions     # CatalogoDeFuncoes, Funcao e implementações nativas (FuncaoMedia, FuncaoSe, ...)
├── parser        # ExpressionBuilder, Expression, Parser, ErroDeParse
├── io            # CsvContextoReader, JsonContextoReader, AvaliacaoEmLote, ContextoDeAluno,
│                 # ResultadoAluno, ErroDeLeituraDeDados
├── ast           # Expr (sealed interface da AST)
└── lexer         # Lexer, Token, TipoToken, ErroLexico
```

---

## 2. Guia Rápido (Quick Start)

### Exemplo 1: Avaliação Numérica Oficial (`BigDecimal`)

```java
import com.gradeengine.engine.interpreter.ContextoDeCalculo;
import com.gradeengine.engine.interpreter.ErroDoMotor;
import com.gradeengine.engine.interpreter.GradeEngine;
import com.gradeengine.engine.interpreter.PoliticaArredondamento;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

public class ExemploNumerico {
    public static void main(String[] args) throws ErroDoMotor {
        GradeEngine engine = new GradeEngine();

        ContextoDeCalculo contexto = ContextoDeCalculo.deDecimais(Map.of(
            "N1", new BigDecimal("7.3"),
            "N2", new BigDecimal("8.2")
        ));

        PoliticaArredondamento politica = new PoliticaArredondamento(1, RoundingMode.HALF_UP);

        // (7.3 + 8.2) / 2 = 7.75 -> arredondado para 7.8
        BigDecimal notaFinal = engine.avaliarDecimal("MEDIA(N1, N2)", contexto, politica);
        System.out.println("Nota final: " + notaFinal); // 7.8
    }
}
```

### Exemplo 2: Avaliação Categórica (Situação Final)

```java
import com.gradeengine.engine.interpreter.ContextoDeCalculo;
import com.gradeengine.engine.interpreter.ErroDoMotor;
import com.gradeengine.engine.interpreter.GradeEngine;
import com.gradeengine.engine.interpreter.ValorFormula;

public class ExemploCategorico {
    public static void main(String[] args) throws ErroDoMotor {
        GradeEngine engine = new GradeEngine();

        String formula = """
            DEFINIR media = MEDIA(N1, N2)
            CASO
              QUANDO FREQ < 75 ENTAO RETORNAR "REPROVADO_FALTA"
              QUANDO media >= 7 ENTAO RETORNAR "APROVADO"
              QUANDO media >= 4 ENTAO RETORNAR "EXAME"
              SENAO RETORNAR "REPROVADO_NOTA"
            FIM
            """;

        ContextoDeCalculo ctx = new ContextoDeCalculo()
            .adicionar("N1", 9.0)
            .adicionar("N2", 8.5)
            .adicionar("FREQ", 60.0);

        ValorFormula resultado = engine.avaliarValor(formula, ctx);

        String saida = switch (resultado) {
            case ValorFormula.ValorDecimal d -> "Nota: " + d.valor();
            case ValorFormula.ValorTexto t -> "Situação: " + t.valor();
        };
        System.out.println(saida); // Situação: REPROVADO_FALTA
    }
}
```

### Exemplo 3: Validação no Cadastro sem `try/catch`

```java
import com.gradeengine.engine.interpreter.GradeEngine;
import com.gradeengine.engine.validator.ResultadoValidacao;

public class ExemploValidacao {
    public static void main(String[] args) {
        GradeEngine engine = new GradeEngine();

        ResultadoValidacao res = engine.validarFormula("SE(MEDIA(P1, P2) >= 6, MEDIA(P1, P2), SE_VAZIO(REC, 0))");

        if (res instanceof ResultadoValidacao.Valida v) {
            System.out.println("Válida! Tipo: " + v.tipoSaida());       // NUMERIC
            System.out.println("Variáveis: " + v.variaveis());        // [P1, P2, REC]
            System.out.println("AST: " + v.descricao());
        } else if (res instanceof ResultadoValidacao.Invalida inv) {
            System.err.println("Erro de sintaxe: " + inv.mensagemDeErro());
        }
    }
}
```

---

## 3. Fachada Principal: `GradeEngine`

`com.gradeengine.engine.interpreter.GradeEngine` é o ponto de entrada recomendado para a maioria das aplicações.

### Construtores

| Construtor | Descrição |
| :--- | :--- |
| `public GradeEngine()` | Inicializa o motor usando `CatalogoDeFuncoes.padrao()`. |
| `public GradeEngine(CatalogoDeFuncoes catalogo)` | Inicializa o motor com um catálogo customizado (se `null`, usa o catálogo padrão). |

### Concorrência e Reutilização

* `GradeEngine` é **thread-safe** para avaliações concorrentes: o cache de AST usa `ConcurrentHashMap<String, Expr>` e os nós de `Expr` são `record`s imutáveis.
* Recomenda-se manter **uma única instância compartilhada** (por catálogo) na aplicação para maximizar o reaproveitamento do cache de AST.

### Métodos de Avaliação Decimal (`BigDecimal`)

Recomendados para todo cálculo oficial de notas em produção.

| Método | Retorno | Comportamento |
| :--- | :--- | :--- |
| `avaliarDecimal(String formula, ContextoDeCalculo contexto, PoliticaArredondamento politica)` | `BigDecimal` | Avalia em aritmética decimal exata e aplica `politica` ao resultado final. |
| `avaliarDecimal(String formula, ContextoDeCalculo contexto)` | `BigDecimal` | Usa `PoliticaArredondamento.padrao()` (`1` casa, `HALF_UP`). |
| `avaliarDecimal(String formula, Map<String, BigDecimal> notas, PoliticaArredondamento politica)` | `BigDecimal` | Atalho criando `ContextoDeCalculo.deDecimais(notas)`. |
| `avaliarDecimal(String formula, Map<String, BigDecimal> notas)` | `BigDecimal` | Atalho com `ContextoDeCalculo.deDecimais(notas)` e `PoliticaArredondamento.padrao()`. |
| `avaliarDecimalComTrilha(String formula, ContextoDeCalculo contexto, PoliticaArredondamento politica)` | `ResultadoSimulacao` | Retorna o `BigDecimal` arredondado e a lista ordenada de `PassoDeCalculo`. |

> **Atenção:** Todos os métodos `avaliarDecimal*` lançam `ErroDoMotor` (com causa `ErroDeCalculo.TipoDeSaidaIncompativel`) se a fórmula inferir saída textual (`TipoValor.TEXT`).

### Métodos de Avaliação Tipada (`ValorFormula`)

Suportam tanto fórmulas numéricas quanto categóricas (`"APROVADO"`, `"SS"`, etc.).

| Método | Retorno | Comportamento |
| :--- | :--- | :--- |
| `avaliarValor(String formula, ContextoDeCalculo contexto, PoliticaArredondamento politica)` | `ValorFormula` | Retorna `ValorDecimal` (com `politica` aplicada) ou `ValorTexto` (exato, sem arredondamento). |
| `avaliarValor(String formula, ContextoDeCalculo contexto)` | `ValorFormula` | Usa `PoliticaArredondamento.padrao()` caso a fórmula seja numérica. |
| `avaliarValor(String formula, Map<String, BigDecimal> notas, PoliticaArredondamento politica)` | `ValorFormula` | Atalho com `ContextoDeCalculo.deDecimais(notas)`. |
| `avaliarValorComTrilha(String formula, ContextoDeCalculo contexto, PoliticaArredondamento politica)` | `ResultadoAvaliacao` | Retorna `ValorFormula` e a trilha completa (`List<PassoDeCalculo>`). |

### Métodos de Conveniência (`double`)

| Método | Retorno | Comportamento |
| :--- | :--- | :--- |
| `avaliar(String formula, ContextoDeCalculo contexto)` | `double` | Avalia via `AvaliadorDecimal` e converte o valor bruto com `.doubleValue()`. |
| `avaliar(String formula, Map<String, Double> notas)` | `double` | Atalho com `ContextoDeCalculo.de(notas)`. |

> **Importante:** `avaliar(...)` **não** aplica `PoliticaArredondamento` — ele retorna `.doubleValue()` do resultado decimal bruto. Para arredondamento formal, utilize `avaliarDecimal(...)` ou `avaliarValor(...)`. Também rejeita fórmulas textuais com `ErroDeCalculo.TipoDeSaidaIncompativel`.

### Métodos de Validação, Introspecção e Cache

| Método | Retorno | Comportamento |
| :--- | :--- | :--- |
| `validarFormula(String formula)` | `ResultadoValidacao` | Faz parse e inferência de tipo sem lançar exceção; retorna `Valida` (com descrição, variáveis e `TipoValor`) ou `Invalida`. |
| `validar(String formula)` | `String` | Faz parse, popula o cache e retorna `Expr.descrever(ast)`; lança `ErroDoMotor` se inválida. |
| `extrairVariaveis(String formula)` | `Set<String>` | Retorna as variáveis externas referenciadas na fórmula, preservando ordem de aparição e **excluindo** variáveis locais declaradas com `DEFINIR`. |
| `inferirTipo(String formula)` | `TipoValor` | Infere estaticamente `TipoValor.NUMERIC` ou `TipoValor.TEXT`. |
| `parsear(String formula)` | `Expr` | Retorna a AST já parseada e cacheada. |
| `catalogo()` | `CatalogoDeFuncoes` | Retorna o catálogo de funções associado a esta instância. |
| `tamanhoCache()` | `int` | Quantidade de fórmulas distintas armazenadas no cache interno. |

---

## 4. Contexto de Cálculo e Política de Arredondamento

### `ContextoDeCalculo` (`com.gradeengine.engine.interpreter.ContextoDeCalculo`)

Encapsula o mapa de variáveis (`Map<String, BigDecimal>`) fornecidas para a avaliação de uma fórmula.

#### Construtores e Fábricas

* `new ContextoDeCalculo()` — contexto vazio.
* `new ContextoDeCalculo(Map<String, Double> notasIniciais)` — inicializa convertendo via `BigDecimal.valueOf(double)`.
* `ContextoDeCalculo.de(Map<String, Double> notas)` — fábrica estática equivalente ao construtor acima.
* `ContextoDeCalculo.deDecimais(Map<String, BigDecimal> notas)` — fábrica recomendada para preservar precisão decimal exata.
* `ContextoDeCalculo.vazio()` — retorna um novo contexto vazio.

#### Mutação e Consulta

* `ContextoDeCalculo adicionar(String codigo, double nota)` — adiciona/atualiza usando `BigDecimal.valueOf(nota)` e retorna `this` (fluente).
* `ContextoDeCalculo adicionar(String codigo, BigDecimal nota)` — adiciona/atualiza com `BigDecimal` exato e retorna `this`.
* `Optional<Double> buscar(String codigo)` / `Optional<BigDecimal> buscarDecimal(String codigo)`
* `Double obter(String codigo)` / `BigDecimal obterDecimal(String codigo)` — retornam `null` se ausente.
* `boolean contem(String codigo)`
* `Map<String, Double> notas()` / `Map<String, BigDecimal> notasDecimais()` — visões somente-leitura (`Collections.unmodifiableMap`).
* `ContextoDeCalculo copia()` — cria uma cópia rasa independente.

#### Regras de Comportamento

1. **Case-sensitive:** Os códigos de variáveis no `ContextoDeCalculo` diferenciam maiúsculas de minúsculas (`"P1"` e `"p1"` são variáveis distintas).
2. **Isolamento de `DEFINIR`:** Quando uma fórmula possui declarações locais `DEFINIR x = ...`, o avaliador cria `contexto.copia()` antes de inserir as variáveis locais, nunca alterando o objeto passado pelo chamador.
3. **Mutabilidade:** Não compartilhe a mesma instância de `ContextoDeCalculo` entre threads enquanto realiza chamadas a `adicionar(...)`.

---

### `PoliticaArredondamento` (`com.gradeengine.engine.interpreter.PoliticaArredondamento`)

`public record PoliticaArredondamento(int precisao, RoundingMode modo)`

#### Validações no Construtor

* `precisao < 0` lança `IllegalArgumentException`.
* `modo == null` lança `NullPointerException`.

#### Presets Estáticos

| Método | Precisão | `RoundingMode` | Uso típico |
| :--- | :--- | :--- | :--- |
| `PoliticaArredondamento.padrao()` | `1` | `RoundingMode.HALF_UP` | Padrão escolar brasileiro (notas 0 a 10). |
| `PoliticaArredondamento.duasCasas()` | `2` | `RoundingMode.HALF_UP` | Escalas 0 a 100 ou cálculo universitário. |
| `PoliticaArredondamento.truncamento()` | `1` | `RoundingMode.FLOOR` | Truncamento simples na primeira casa decimal. |

#### Comparativo de Arredondamento (`precisao = 1`)

| Valor bruto | `HALF_UP` | `HALF_EVEN` | `FLOOR` | `DOWN` | `CEILING` |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `6.75` | `6.8` | `6.8` | `6.7` | `6.7` | `6.8` |
| `6.85` | `6.9` | `6.8` | `6.8` | `6.8` | `6.9` |
| `-1.25` | `-1.3` | `-1.2` | `-1.3` | `-1.2` | `-1.2` |

> **Nota:** Para fórmulas categóricas (`TipoValor.TEXT`), a `PoliticaArredondamento` é ignorada na saída final (o texto literal é retornado intacto e nenhum passo `ARREDONDAMENTO` é emitido na trilha).

---

## 5. Resultados Tipados e Trilha Explicativa

### `ValorFormula` (`com.gradeengine.engine.interpreter.ValorFormula`)

Interface selada (`sealed interface`) que discrimina o retorno de `avaliarValor` e `avaliarValorComTrilha`:

* `record ValorDecimal(BigDecimal valor) implements ValorFormula` (rejeita `null`)
* `record ValorTexto(String valor) implements ValorFormula` (rejeita `null`)
* `boolean isDecimal()` / `boolean isTexto()`
* `BigDecimal comoDecimal()` — lança `IllegalStateException` se for `ValorTexto`
* `String comoTexto()` — lança `IllegalStateException` se for `ValorDecimal`

### `ResultadoSimulacao`, `ResultadoAvaliacao` e `PassoDeCalculo`

* `public record ResultadoSimulacao(BigDecimal resultado, List<PassoDeCalculo> passos)`
* `public record ResultadoAvaliacao(ValorFormula valor, List<PassoDeCalculo> passos)`
* `public record PassoDeCalculo(String expressao, String resultado, String tipo)`

Valores possíveis de `PassoDeCalculo.tipo()`:

| `tipo` | Quando é registrado | Exemplo de `expressao` → `resultado` |
| :--- | :--- | :--- |
| `VARIAVEL` | Declaração `DEFINIR` executada | `DEFINIR media = MEDIA(N1, N2)` → `5.5` |
| `OPERACAO` | Operação aritmética (`+`, `-`, `*`, `/`) | `N1 + N2` → `11` |
| `FUNCAO` | Chamada de função nativa ou customizada | `MEDIA(N1, N2)` → `5.5` |
| `CONDICAO` | Avaliação de `SE(...)` ou ramo `QUANDO` de `CASO` | `Quando: media >= 7` → `VERDADEIRO → ramo selecionado` |
| `ARREDONDAMENTO` | Aplicação final da `PoliticaArredondamento` (quando altera escala/valor ou trilha vazia) | `Arredondamento (1 casa(s), HALF_UP)` → `7.75 → 7.8` |
| `RETORNO` | Folha textual selecionada em fórmula categórica | `Retorno` → `"APROVADO"` |

#### Exemplo: Imprimindo a Trilha Passo a Passo

```java
GradeEngine engine = new GradeEngine();
String formula = """
    DEFINIR media = MEDIA(N1, N2)
    SE media >= 6 ENTAO
      RETORNAR "APROVADO"
    SENAO
      RETORNAR "EXAME"
    FIM
    """;

ContextoDeCalculo ctx = new ContextoDeCalculo()
    .adicionar("N1", 7.0)
    .adicionar("N2", 5.5);

ResultadoAvaliacao avaliacao = engine.avaliarValorComTrilha(formula, ctx, PoliticaArredondamento.padrao());
System.out.println("Resultado: " + avaliacao.valor().comoTexto());
for (PassoDeCalculo passo : avaliacao.passos()) {
    System.out.printf("[%s] %s => %s%n", passo.tipo(), passo.expressao(), passo.resultado());
}
```

### `ResultadoMeta` (`com.gradeengine.engine.interpreter.ResultadoMeta`)

```java
public record ResultadoMeta(
    boolean alcancavel,
    boolean jaAtingida,
    BigDecimal notaNecessaria,
    BigDecimal notaComMinimo,
    BigDecimal notaComMaximo,
    String mensagem
)
```

Representa o resultado da análise reversa *"Quanto falta para atingir a meta?"* (What-If). Embora o `record` resida no pacote `com.gradeengine.engine.interpreter`, o algoritmo de busca binária/varredura é fornecido pela camada de aplicação (`FormulaExecutionService.calcularNotaNecessaria`) na API REST (`POST /api/v1/formulas/{code}/versions/{version}/target`) e pela função JavaScript `calcularNotaNecessaria` em `validador.js`.

---

## 6. Validação Estática e Inferência de Tipos

Pacote: `com.gradeengine.engine.validator`

### `TipoValor`

```java
public enum TipoValor {
    NUMERIC,
    TEXT
}
```

### `ResultadoValidacao`

Interface selada retornada por `GradeEngine.validarFormula(String)`:

* `record Valida(String descricao, Set<String> variaveis, TipoValor tipoSaida) implements ResultadoValidacao`
  * Sobrecargas disponíveis: `Valida(String descricao)` e `Valida(String descricao, Set<String> variaveis)`.
* `record Invalida(String mensagemDeErro) implements ResultadoValidacao`
* `boolean valida()`

### `InferidorDeTipo`

* `public static TipoValor inferir(Expr expr) throws ErroDeParse.TipoInvalido`
* `public static Set<String> coletarLiteraisTexto(Expr expr)` — coleta todos os literais de texto na AST em ordem de aparição.

#### Invariante de Tipos (v1)

Na DSL, **texto só pode aparecer como folha de retorno**:

1. Números e variáveis inferem `NUMERIC`; literais entre aspas (`"APROVADO"`) inferem `TEXT`.
2. Operações aritméticas (`+`, `-`, `*`, `/`), comparações (`>`, `<`, `>=`, `<=`, `=`, `!`) e operadores lógicos (`E`, `OU`, `NAO`) exigem operandos `NUMERIC`.
3. Declarações `DEFINIR x = expr` exigem valor `NUMERIC`.
4. `SE(cond, a, b)` / `IF(cond, a, b)` e `CASO ... QUANDO ... SENAO ... FIM`:
   * Todas as condições exigem `NUMERIC`.
   * Todos os ramos de retorno devem inferir o **mesmo** tipo (`NUMERIC` ou `TEXT`). Misturar texto e número lança `ErroDeParse.TipoInvalido`.
5. Qualquer outra função (`MEDIA`, `MIN`, `MAX`, `SOMA`, etc.) exige argumentos `NUMERIC`.

#### Exemplo: Validando Saídas Permitidas Antes de Salvar

```java
import com.gradeengine.engine.ast.Expr;
import com.gradeengine.engine.interpreter.ErroDoMotor;
import com.gradeengine.engine.interpreter.GradeEngine;
import com.gradeengine.engine.validator.InferidorDeTipo;
import com.gradeengine.engine.validator.TipoValor;

import java.util.List;
import java.util.Set;

GradeEngine engine = new GradeEngine();
String formula = """
    SE FREQ < 75 ENTAO
      RETORNAR "REPROVADO_FALTA"
    SENAO SE MEDIA(N1, N2) >= 6 ENTAO
      RETORNAR "APROVADO"
    SENAO
      RETORNAR "REPROVADO_NOTA"
    FIM
    """;

Expr ast = engine.parsear(formula);
if (engine.inferirTipo(formula) == TipoValor.TEXT) {
    Set<String> saidasNaFormula = InferidorDeTipo.coletarLiteraisTexto(ast);
    List<String> catalogoPermitido = List.of("APROVADO", "REPROVADO_NOTA", "REPROVADO_FALTA");
    boolean todasPermitidas = catalogoPermitido.containsAll(saidasNaFormula);
    System.out.println("Saídas válidas contra catálogo: " + todasPermitidas); // true
}
```

---

## 7. API Fluente estilo `exp4j`: `ExpressionBuilder` e `Expression`

Pacote: `com.gradeengine.engine.parser`

Para times familiarizados com o estilo fluente da biblioteca `exp4j`, o motor oferece `ExpressionBuilder` e `Expression` como fachada sobre `GradeEngine` + `ContextoDeCalculo`.

### `ExpressionBuilder`

* `new ExpressionBuilder(String formula)` — cria internamente um `new GradeEngine()`.
* `new ExpressionBuilder(GradeEngine engine, String formula)` — compartilha o cache de AST de uma `GradeEngine` existente (recomendado).
* `ExpressionBuilder variable(String nome)` — declara uma variável esperada.
* `ExpressionBuilder variables(String... nomes)` — declara múltiplas variáveis esperadas.
* `Expression build() throws ErroDoMotor` — faz parse e, **se ao menos uma variável foi declarada**, valida correspondência exata:
  * variável usada na fórmula e não declarada → `ErroDoMotor` com causa `ErroDeParse.VariavelNaoDeclarada`;
  * variável declarada e não usada na fórmula → `ErroDoMotor` com causa `ErroDeParse.VariavelNaoDeclarada`.

### `Expression`

* `Expression setVariable(String nome, double valor)`
* `double evaluate() throws ErroDoMotor`

> **Aviso de Thread-Safety:** `Expression` **não é thread-safe**, pois mantém um `ContextoDeCalculo` mutável interno. Em ambientes concorrentes, compartilhe a `GradeEngine` e crie uma `Expression` por thread/requisição.

#### Exemplo

```java
import com.gradeengine.engine.interpreter.ErroDoMotor;
import com.gradeengine.engine.interpreter.GradeEngine;
import com.gradeengine.engine.parser.Expression;
import com.gradeengine.engine.parser.ExpressionBuilder;

GradeEngine engineCompartilhada = new GradeEngine();

Expression expr = new ExpressionBuilder(engineCompartilhada, "MEDIA(P1, P2)")
    .variables("P1", "P2")
    .build();

expr.setVariable("P1", 7.5)
    .setVariable("P2", 8.5);

double media = expr.evaluate(); // 8.0
```

---

## 8. Processamento em Lote e Leitores CSV/JSON

Pacote: `com.gradeengine.engine.io`

### Classes e Contratos

| Tipo | Assinatura / Campos | Descrição |
| :--- | :--- | :--- |
| `CsvContextoReader` | `static List<ContextoDeAluno> ler(Reader reader) throws ErroDeLeituraDeDados` | Lê CSV com cabeçalho obrigatório `aluno`; demais colunas são convertidas para `double` (com `trim`). |
| `JsonContextoReader` | `static List<ContextoDeAluno> ler(Reader reader) throws ErroDeLeituraDeDados` | Lê array JSON de objetos onde `"aluno"` é textual e demais propriedades são numéricas. |
| `ContextoDeAluno` | `record ContextoDeAluno(String aluno, ContextoDeCalculo contexto)` | Associa o identificador do aluno ao seu contexto. |
| `AvaliacaoEmLote` | `static List<ResultadoAluno> avaliar(GradeEngine engine, String formula, List<ContextoDeAluno> alunos)` | Avalia a fórmula para todos os alunos isolando falhas individuais. |
| `ResultadoAluno` | `sealed interface` (`Ok(String aluno, double nota)`, `Erro(String aluno, ErroDoMotor erro)`) | Resultado individual de cada aluno no lote. |

### Exemplo com CSV e Tratamento Individual de Erros

```java
import com.gradeengine.engine.interpreter.GradeEngine;
import com.gradeengine.engine.io.AvaliacaoEmLote;
import com.gradeengine.engine.io.ContextoDeAluno;
import com.gradeengine.engine.io.CsvContextoReader;
import com.gradeengine.engine.io.ErroDeLeituraDeDados;
import com.gradeengine.engine.io.ResultadoAluno;

import java.io.StringReader;
import java.util.List;

String csv = """
    aluno,P1,P2
    Joao,8.0,6.0
    Maria,7.5,9.5
    """;

List<ContextoDeAluno> alunos = CsvContextoReader.ler(new StringReader(csv));
List<ResultadoAluno> resultados = AvaliacaoEmLote.avaliar(new GradeEngine(), "MEDIA(P1, P2)", alunos);

for (ResultadoAluno item : resultados) {
    switch (item) {
        case ResultadoAluno.Ok ok -> System.out.printf("%s: %.1f%n", ok.aluno(), ok.nota());
        case ResultadoAluno.Erro err -> System.err.printf("%s falhou: %s%n", err.aluno(), err.erro().getMessage());
    }
}
```

### Exemplo com JSON e Arredondamento / Saída Categórica

Como `AvaliacaoEmLote.avaliar` retorna `double` sem arredondamento formal, para fechamento oficial em `BigDecimal` ou fórmulas categóricas basta reutilizar `JsonContextoReader` (ou `CsvContextoReader`) com `engine.avaliarValor`:

```java
String json = """
    [
      {"aluno": "Joao", "N1": 8.0, "N2": 7.5, "FREQ": 90},
      {"aluno": "Maria", "N1": 9.0, "N2": 9.0, "FREQ": 60}
    ]
    """;

GradeEngine engine = new GradeEngine();
PoliticaArredondamento politica = PoliticaArredondamento.padrao();
String formula = "SE(FREQ < 75, \"REPROVADO_FALTA\", SE(MEDIA(N1, N2) >= 6, \"APROVADO\", \"EXAME\"))";

for (ContextoDeAluno aluno : JsonContextoReader.ler(new StringReader(json))) {
    ValorFormula valor = engine.avaliarValor(formula, aluno.contexto(), politica);
    System.out.println(aluno.aluno() + " -> " + valor.comoTexto());
}
```

---

## 9. Catálogo de Funções Nativas e Extensibilidade (OCP)

Pacote: `com.gradeengine.engine.functions`

### Funções Nativas Disponíveis

Todas as chamadas de função são **case-insensitive** (`media(...)`, `MEDIA(...)`, `Media(...)`).

| Função Canônica | Aliases | Aridade | Comportamento e Casos de Borda | Exemplo |
| :--- | :--- | :--- | :--- | :--- |
| `MEDIA` | — | `>= 1` | Média aritmética simples em `BigDecimal` (`MathContext.DECIMAL64`). | `MEDIA(P1, P2, P3)` |
| `MEDIA_PONDERADA` | — | Par, `>= 2` | Pares `(valor, peso)`. Lança `ErroDeParse.ArgumentoInvalido` se ímpar; `ErroDeCalculo.DivisaoPorZero` se soma dos pesos = `0`. | `MEDIA_PONDERADA(P1, 2, P2, 3)` |
| `MEDIA_MAIORES` | — | `>= 2` | `MEDIA_MAIORES(n, a1, a2, ...)`: média das `n` maiores notas. Lança `ErroDeCalculo.FuncaoInvalida` se `n <= 0`; limita `n` automaticamente ao total de notas disponíveis. | `MEDIA_MAIORES(2, P1, P2, P3)` |
| `SOMA` | `SUM` | `>= 1` | Soma exata de todos os argumentos em `BigDecimal`. | `SOMA(ATIV1, ATIV2, ATIV3)` |
| `MIN` | `MINIMO`, `MÍNIMO`, `MENOR` | `>= 1` | Menor valor entre os argumentos. | `MIN(P1, P2, P3)` |
| `MAX` | `MAXIMO`, `MÁXIMO`, `MAIOR` | `>= 1` | Maior valor entre os argumentos. | `MAX(P1, SE_VAZIO(SUB, 0))` |
| `SE` | `IF` | `3` | `SE(cond, v, f)`: 1º argumento obrigatório de comparação/lógico. Avaliação preguiçosa (*short-circuit*). Suporta retorno numérico ou textual (ambos do mesmo tipo). | `SE(MEDIA(N1, N2) >= 6, MEDIA(N1, N2), REC)` |
| `SE_VAZIO` | — | `2` | Se o 1º argumento for uma variável ausente no `ContextoDeCalculo`, avalia e retorna o 2º argumento sem erro. | `SE_VAZIO(REC, 0)` |
| `ARRED` | `ROUND` | `1..2` | Arredonda usando `RoundingMode.HALF_UP` para `casas` decimais (padrão `0` casas se omitido). | `ARRED((P1 + P2) / 2, 1)` |
| `LIMITAR` | `CLAMP` | `3` | `LIMITAR(valor, min, max)`: restringe `valor` ao intervalo fechado `[min, max]`. | `LIMITAR(MEDIA(P1, P2) + BONUS, 0, 10)` |

### `CatalogoDeFuncoes`

* `CatalogoDeFuncoes.padrao()` — retorna a instância singleton padrão com as 10 funções nativas.
* `new CatalogoDeFuncoes()` — cria um catálogo independente já populado com as funções padrão, ideal para registrar extensões isoladas sem mutar o catálogo global.
* `void registrar(Funcao funcao)` — registra a função pelo nome canônico e todos os seus aliases (normalizados em minúsculas).
* `Optional<Funcao> buscar(String nome)` / `boolean contem(String nome)` / `Collection<Funcao> todas()`

### Interface `Funcao`

```java
public interface Funcao {
    String nome();
    default List<String> aliases() { return List.of(); }
    int aridadeMinima();
    default int aridadeMaxima() { return Integer.MAX_VALUE; }
    default String descricao() { return ""; }
    default void validarParse(List<Expr> args) throws ErroDeParse { ... }

    @FunctionalInterface
    interface StepDecimal {
        BigDecimal avaliar(Expr expr) throws ErroDeCalculo;
    }

    BigDecimal avaliarDecimal(List<Expr> args, ContextoDeCalculo contexto, StepDecimal step) throws ErroDeCalculo;

    default BigDecimal avaliarDecimalComTrilha(
        Expr.Funcao chamada,
        ContextoDeCalculo contexto,
        StepDecimal step,
        List<PassoDeCalculo> passos
    ) throws ErroDeCalculo { ... }
}
```

### Exemplo: Criando e Registrando uma Função Customizada (OCP)

```java
import com.gradeengine.engine.ast.Expr;
import com.gradeengine.engine.functions.CatalogoDeFuncoes;
import com.gradeengine.engine.functions.Funcao;
import com.gradeengine.engine.interpreter.ContextoDeCalculo;
import com.gradeengine.engine.interpreter.ErroDeCalculo;
import com.gradeengine.engine.interpreter.ErroDoMotor;
import com.gradeengine.engine.interpreter.GradeEngine;
import com.gradeengine.engine.interpreter.PoliticaArredondamento;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

public final class FuncaoTeto implements Funcao {
    @Override public String nome() { return "teto"; }
    @Override public List<String> aliases() { return List.of("ceil"); }
    @Override public int aridadeMinima() { return 1; }
    @Override public int aridadeMaxima() { return 1; }
    @Override public String descricao() { return "Arredonda para o próximo inteiro acima."; }

    @Override
    public BigDecimal avaliarDecimal(List<Expr> args, ContextoDeCalculo contexto, StepDecimal step)
            throws ErroDeCalculo {
        return step.avaliar(args.get(0)).setScale(0, RoundingMode.CEILING);
    }
}

// Uso isolado sem alterar CatalogoDeFuncoes.padrao():
CatalogoDeFuncoes catalogo = new CatalogoDeFuncoes();
catalogo.registrar(new FuncaoTeto());

GradeEngine engine = new GradeEngine(catalogo);
BigDecimal res = engine.avaliarDecimal("TETO(6.2)", ContextoDeCalculo.vazio(), PoliticaArredondamento.padrao());
// res == 7.0
```

---

## 10. Referência da Linguagem (DSL)

### Literais e Comentários

* **Números:** inteiros ou decimais com ponto (`10`, `7.5`).
* **Percentuais:** sufixo `%` divide automaticamente por `100` (`75%` equivale a `0.75`).
* **Textos (Categóricos):** delimitados por aspas duplas (`"APROVADO"`). Suportam escape `\"` e `\\`. Quebras de linha dentro de aspas lançam `ErroLexico.TextoNaoFechado`.
* **Comentários:** iniciam com `#` e vão até o final da linha.
* **Separador `;`:** opcional e ignorado pelo lexer (útil para separar visualmente declarações `DEFINIR`).

### Operadores e Precedência

Da **maior** para a **menor** precedência:

1. Parênteses `( ... )`, literais, variáveis, chamadas de função e blocos `CASO ... FIM` / `SE ... FIM`
2. Multiplicação `*` e divisão `/` (associatividade à esquerda)
3. Adição `+` e subtração `-` (associatividade à esquerda)
4. Comparadores relacionais: `>`, `<`, `>=`, `<=`, `=`, `!`
5. Negação lógica: `NAO`, `NÃO`, `NOT`
6. Conjunção lógica: `E`, `AND`, `&`, `&&`
7. Disjunção lógica: `OU`, `OR`, `|`, `||`

> **Atenção aos comparadores:** Na DSL, igualdade usa um único sinal `=` e diferença usa um único ponto de exclamação `!` (ex.: `TURNO = 1` e `STATUS ! 0`). Os operadores `==` e `!=` não fazem parte da sintaxe de entrada da DSL.

### Variáveis Intermediárias (`DEFINIR`) e `RETORNAR`

* `DEFINIR nome = expressao` declara uma variável local em escopo do bloco atual (pode ser usada em declarações seguintes e no resultado do bloco).
* `RETORNAR` é uma palavra-chave opcional que antecede a expressão final de um bloco ou ramo.

### Estruturas Condicionais

#### 1. Função `SE(condicao, verdadeiro, falso)` (ou `IF`)

Ideal para expressões em linha:

```text
SE(MEDIA(N1, N2) >= 6, MEDIA(N1, N2), SE_VAZIO(REC, 0))
```

#### 2. Bloco `SE ... ENTAO ... SENAO ... FIM`

Aceita `ENTAO`/`ENTÃO`, `SENAO`/`SENÃO`, `SENAO SE` encadeado e terminador opcional `FIM` (ou `FIM_SE`):

```text
DEFINIR mp = MEDIA(N1, N2)
SE FREQ < 75 ENTAO
  RETORNAR "REPROVADO_FALTA"
SENAO SE mp >= 7 ENTAO
  RETORNAR "APROVADO"
SENAO
  RETORNAR "EXAME"
FIM
```

#### 3. Bloco `CASO ... QUANDO ... SENAO ... FIM`

Avalia sequencialmente os ramos `QUANDO` com curto-circuito e exige um ramo final `SENAO` (terminador `FIM`/`FIM_CASO` opcional):

```text
DEFINIR mf = MEDIA(N1, N2)
CASO
  QUANDO FREQ < 75 ENTAO RETORNAR "SR"
  QUANDO mf >= 9 ENTAO RETORNAR "SS"
  QUANDO mf >= 7 ENTAO RETORNAR "MS"
  QUANDO mf >= 5 ENTAO RETORNAR "MM"
  SENAO RETORNAR "II"
FIM
```

---

## 11. Hierarquia de Exceções e Tratamento de Erros

Todos os erros de compilação e execução da fórmula são encapsulados em `ErroDoMotor` (checked exception), cuja causa raiz (`getCause()`) é uma das três hierarquias seladas abaixo:

```text
ErroDoMotor (Exception)
 ├── ErroLexico (sealed)
 │    ├── CaractereInvalido      # Caractere não reconhecido ou escape inválido
 │    ├── MultiplosPontos        # Número com mais de um ponto decimal (ex: 7.5.3)
 │    ├── NumeroInvalido         # Falha ao converter literal numérico
 │    └── TextoNaoFechado        # Aspas abertas sem fechamento na mesma linha
 ├── ErroDeParse (sealed)
 │    ├── ParenteseNaoFechado    # '(' sem ')' correspondente
 │    ├── ExpressaoInvalida      # Token inesperado ou fim prematuro da expressão
 │    ├── FuncaoInvalida         # Função não registrada no CatalogoDeFuncoes
 │    ├── QuantidadeDeArgumentosInvalida
 │    ├── ArgumentoInvalido      # Ex.: condição ausente em SE/QUANDO, aridade ímpar em MEDIA_PONDERADA
 │    ├── ProfundidadeExcedida   # Aninhamento > 200 níveis
 │    ├── VariavelNaoDeclarada   # Discrepância no ExpressionBuilder.build()
 │    └── TipoInvalido           # Mistura de texto e número ou texto em operação numérica
 └── ErroDeCalculo (sealed)
      ├── VariavelInexistente    # Variável ausente no ContextoDeCalculo (possui método variavel())
      ├── FuncaoInvalida         # Parâmetro inválido em runtime (ex: n <= 0 em MEDIA_MAIORES)
      ├── DivisaoPorZero         # Divisor zero em '/' ou soma de pesos zero em MEDIA_PONDERADA
      ├── ImpossivelAvaliar      # Nó inválido para o avaliador
      └── TipoDeSaidaIncompativel # Fórmula textual chamada via avaliar() / avaliarDecimal()
```

Para leitura de arquivos em lote (`CsvContextoReader` / `JsonContextoReader`), erros de formato lançam `ErroDeLeituraDeDados`.

### Exemplo: Tratamento Estruturado com Pattern Matching (Java 21)

```java
try {
    BigDecimal nota = engine.avaliarDecimal(formula, contexto);
    System.out.println("Nota: " + nota);
} catch (ErroDoMotor erro) {
    switch (erro.getCause()) {
        case ErroDeCalculo.VariavelInexistente v ->
            System.err.println("Faltou informar a nota: " + v.variavel());
        case ErroDeCalculo.DivisaoPorZero d ->
            System.err.println("Erro matemático: divisão por zero.");
        case ErroDeCalculo.TipoDeSaidaIncompativel t ->
            System.err.println("Use avaliarValor() para fórmulas categóricas.");
        case ErroDeParse p ->
            System.err.println("Erro de sintaxe/tipo na fórmula: " + p.getMessage());
        case ErroLexico l ->
            System.err.println("Erro léxico na fórmula: " + l.getMessage());
        default ->
            System.err.println("Falha inesperada: " + erro.getMessage());
    }
}
```

---

## 12. API de Baixo Nível (Lexer, Parser, AST e Avaliadores)

Para ferramentas de análise estática, compiladores ou integrações avançadas que precisem inspecionar tokens ou a árvore sintática diretamente:

| Componente | Pacote | Principais Métodos Públicos |
| :--- | :--- | :--- |
| `Lexer` | `engine.lexer` | `new Lexer(String input)`, `Optional<Token> nextToken()`, `List<Token> tokens()` |
| `Token` / `TipoToken` | `engine.lexer` | `record Token(TipoToken tipo, String texto, double valorNumero)`, `is(TipoToken)` |
| `Parser` | `engine.parser` | `new Parser(List<Token>)`, `new Parser(List<Token>, CatalogoDeFuncoes)`, `Expr parse()` |
| `Expr` | `engine.ast` | `sealed interface` com nós `Numero`, `Texto`, `Variavel`, `Soma`, `Subtracao`, `Multiplicacao`, `Divisao`, `Maior`, `Menor`, `Igual`, `Diferente`, `MaiorIgual`, `MenorIgual`, `LogicoE`, `LogicoOu`, `LogicoNao`, `Atribuicao`, `Bloco`, `Quando`, `Caso`, `Funcao`; helpers estáticos `variaveisReferenciadas`, `isComparacao`, `descrever`, `asChamada`, `escaparTexto`. |
| `AvaliadorDecimal` | `engine.interpreter` | `avaliar(Expr, ContextoDeCalculo[, PoliticaArredondamento[, CatalogoDeFuncoes]])`, `avaliarComTrilha(...)`, `formatarExpr(Expr)`, `formatarNumero(BigDecimal)` |
| `AvaliadorFormula` | `engine.interpreter` | `avaliar(Expr, ContextoDeCalculo, PoliticaArredondamento, CatalogoDeFuncoes)`, `avaliarComTrilha(...)` |
| `AvaliadorCondicao` | `engine.interpreter` | `avaliar(Expr condExpr, Funcao.StepDecimal step)` |

#### Exemplo: Pipeline Manual

```java
List<Token> tokens = new Lexer("MEDIA(P1, P2) + 1").tokens();
Expr ast = new Parser(tokens, CatalogoDeFuncoes.padrao()).parse();
TipoValor tipo = InferidorDeTipo.inferir(ast); // TipoValor.NUMERIC
Set<String> vars = Expr.variaveisReferenciadas(ast); // [P1, P2]
BigDecimal resultado = AvaliadorDecimal.avaliar(
    ast,
    new ContextoDeCalculo().adicionar("P1", 7.0).adicionar("P2", 8.0),
    PoliticaArredondamento.padrao()
); // 8.5
```

---

## 13. API Pública JavaScript (`validador.js`)

O arquivo [`validador.js`](validador.js) (também servido em `frontend/public/validador.js` e `src/main/resources/static/validador.js`) reimplementa em JavaScript puro a mesma gramática, precedência, limite de profundidade (`200`), inferência de tipos e catálogo de funções do motor Java.

É distribuído como módulo **UMD**:
* **Node.js (CommonJS):** `const { validarFormula, avaliarFormula, calcularNotaNecessaria } = require("./validador.js");`
* **Browser:** expõe `window.validarFormula`, `window.avaliarFormula` e `window.calcularNotaNecessaria`.

> **Fronteira Arquitetural:** `validador.js` destina-se a feedback instantâneo de sintaxe e simulação interativa no navegador (*Formula Studio*). Conforme `AGENTS.md`, **todo cálculo oficial de notas em produção é executado exclusivamente pelo motor determinístico Java (`GradeEngine`)**.

### Funções Exportadas

#### 1. `validarFormula(formula)`

* **Retorno quando válida:**
  ```js
  {
    valida: true,
    descricao: "...",
    variaveis: ["N1", "N2"],
    ast: { ... },
    tipoSaida: "NUMERIC", // ou "TEXT"
    literaisTexto: []     // textos literais encontrados na AST
  }
  ```
* **Retorno quando inválida:**
  ```js
  { valida: false, erro: "mensagem de erro" }
  ```

#### 2. `avaliarFormula(formula, inputs, roundingPolicy)`

* `inputs`: objeto simples `{ N1: 7.5, N2: 8.0 }`
* `roundingPolicy` (opcional): `{ precision: 1, mode: "HALF_UP" }` (padrão `precision: 1`, `mode: "HALF_UP"`)
* **Retorno (numérica):**
  ```js
  {
    ok: true,
    tipoSaida: "NUMERIC",
    resultType: "NUMERIC",
    resultado: 7.8,
    resultadoTexto: null,
    passos: [ ... ],
    trilha: { variaveis: { ... }, condicoes: { ... }, caminhosAtivos: [ ... ] }
  }
  ```
* **Retorno (categórica):**
  ```js
  {
    ok: true,
    tipoSaida: "TEXT",
    resultType: "CATEGORICAL",
    resultado: null,
    resultadoTexto: "APROVADO",
    passos: [ ... ],
    trilha: { ... }
  }
  ```
* **Retorno quando falha:** `{ ok: false, erro: "mensagem de erro" }`

#### 3. `calcularNotaNecessaria(formula, inputs, targetVar, targetGrade, minVal, maxVal, roundingPolicy)`

Calcula a menor nota necessária na variável `targetVar` (dentro do intervalo `[minVal, maxVal]`, padrão `[0, 10]`, passo `0.1`) para atingir `targetGrade`.

* **Retorno:**
  ```js
  {
    alcancavel: true,
    jaAtingida: false,
    notaNecessaria: 6.5,
    notaComMinimo: 3.0,
    notaComMaximo: 8.0,
    mensagem: "Precisa tirar pelo menos 6.5 em N2 para atingir 6."
  }
  ```
  *(Fórmulas categóricas retornam `alcancavel: false` com mensagem explicativa).*

### Exemplo em Node.js

```javascript
const { validarFormula, avaliarFormula, calcularNotaNecessaria } = require("./validador.js");

const formula = "SE(MEDIA(N1, N2) >= 6, MEDIA(N1, N2), SE_VAZIO(REC, 0))";

const validacao = validarFormula(formula);
console.log("Válida:", validacao.valida, "Variáveis:", validacao.variaveis);

const simulacao = avaliarFormula(formula, { N1: 5.0, N2: 5.5, REC: 7.0 }, { precision: 1, mode: "HALF_UP" });
console.log("Resultado:", simulacao.resultado); // 7

const meta = calcularNotaNecessaria("MEDIA(N1, N2)", { N1: 4.0 }, "N2", 6.0, 0, 10, { precision: 1, mode: "HALF_UP" });
console.log(meta.mensagem); // Precisa tirar pelo menos 8 em N2 para atingir 6.
```
