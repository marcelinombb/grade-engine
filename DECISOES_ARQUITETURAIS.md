# Registro de Decisões de Arquitetura (ADR)
## Academic Formula Platform

Este documento registra as decisões de arquitetura e produto acordadas para a evolução do motor de cálculo de notas para a **Academic Formula Platform**.

---

### ADR 001: Separação entre Calculation Engine e Academic Formula Platform

* **Data:** 29/11/2026
* **Status:** Aprovado

#### Contexto
A proposta inicial contemplava a expansão da sintaxe da DSL para incluir blocos declarativos estruturados (`FORMULA { INPUTS { ... } CALCULATE { ... } OUTPUT ... }`). No entanto, o motor existente (`grade-engine` / `exitus_grade_engine`) já possui lexer, parser, AST e avaliação funcional para expressões matemáticas.

#### Decisão
1. **Preservar a DSL atual:** A DSL permanece como uma linguagem pura de expressões matemáticas (ex: `MEDIA(N1, N2, N3)`, `SE(MEDIA(P1, P2) >= 6, 10, 0)`).
2. **Metadados fora da DSL:** A definição de contratos (entradas, tipos como `DECIMAL`, intervalos permitidos, obrigatoriedade) passa a ser gerenciada pela plataforma através de esquemas estruturados (ex: JSON).
3. **Desacoplamento de responsabilidades:**
   * **Calculation Engine:** Biblioteca independente de cálculo. Recebe uma expressão e um contexto (mapa de variáveis) e retorna o resultado determinístico.
   * **Academic Formula Platform:** Camada de governança responsável por cadastro, validação de contratos, versionamento, suítes de testes, publicação e auditoria de execuções.
4. **Critério para evolução futura da DSL:** A inclusão de sintaxe para blocos declarativos só ocorrerá se houver necessidade concreta de múltiplos cálculos intermediários, dependências complexas ou múltiplos retornos que não possam ser resolvidos de forma limpa pela abordagem atual.

#### Consequências
* Menor tempo de desenvolvimento e redução de complexidade no interpretador.
* O motor de cálculo permanece leve, sem dependências externas e altamente reutilizável.
* O Formula Studio pode trabalhar com formulários estruturados amigáveis para cadastro de variáveis em vez de exigir que o usuário digite código fonte completo.

---

### ADR 002: Validação Estática e Casos de Teste como Requisito de Publicação

* **Data:** 29/11/2026
* **Status:** Aprovado

#### Contexto
Fórmulas acadêmicas afetam diretamente o histórico escolar dos alunos. Erros de digitação de variáveis ou regressões lógicas após alterações não podem chegar ao ambiente de produção.

#### Decisão
1. **Validação Estática Cruzada:** A plataforma analisa a AST gerada pelo motor e cruza os identificadores utilizados na expressão com a lista declarada de `inputs`:
   * Variável usada na expressão e não declarada em `inputs` $\rightarrow$ Erro de compilação.
   * Variável declarada em `inputs` e não usada na expressão $\rightarrow$ Aviso (*warning*).
2. **Testes Mandatórios para Publicação:** Uma versão de fórmula só pode transicionar do estado de rascunho/desenvolvimento para `PUBLICADA` se possuir casos de teste cadastrados (`FormulaTestCase`) e todos forem executados com sucesso no motor oficial de cálculo.
3. **Imutabilidade pós-publicação:** Uma versão publicada é imutável. Qualquer alteração subsequente exige a criação de uma nova versão (ex: `1.0` $\rightarrow$ `1.1`).

---

### ADR 003: Governança e Papel da Inteligência Artificial

* **Data:** 29/11/2026
* **Status:** Aprovado

#### Contexto
A plataforma prevê o uso de LLMs para auxiliar usuários (explicar fórmulas, traduzir linguagem natural para expressões e sugerir testes).

#### Decisão
1. **IA estritamente consultiva:** A IA não toma decisões acadêmicas, não calcula notas oficiais e não publica fórmulas automaticamente.
2. **Execução determinística:** O cálculo oficial de notas é sempre executado pelo Calculation Engine determinístico.
3. **Privacidade e LGPD:** Nenhuma informação identificável de alunos (PII) é enviada a modelos de linguagem; o assistente opera apenas com metadados e expressões abstratas.

---

### ADR 004: Modelo Híbrido de Propriedade de Fórmulas

* **Data:** 29/11/2026
* **Status:** Aprovado

#### Decisão
Adotar o modelo híbrido: o sistema disponibiliza um catálogo central de modelos de fórmulas pré-configurados (templates oficiais). Cada instituição (tenant) pode reutilizar diretamente ou clonar um modelo para personalização autônoma, mantendo histórico e rastreabilidade da origem.


---

### ADR 005: Modelagem do Domínio e Entidades Principais

* **Data:** 29/11/2026
* **Status:** Aprovado

#### Decisão
O domínio central da plataforma é modelado em quatro entidades principais:

1. **`Formula`**: Representa a identidade e o conceito de uma regra de cálculo (ex: "Média Final do Ensino Fundamental II").
   * Campos: `id` (UUID), `tenant_id` (UUID, nulo para templates globais), `code` (slug único por tenant), `name`, `description`, `origin_template_id` (rastreabilidade se clonado de template), `created_at`.
2. **`FormulaVersion`**: Definição da versão de uma fórmula.
   * Campos: `id` (UUID), `formula_id` (UUID), `version` (string semântica, ex: `1.0`), `expression` (texto da DSL), `inputs_schema` (JSONB com definições de variáveis, tipos, limites e obrigatoriedade), `rounding_policy` (JSONB com precisão e modo), `status` (`DRAFT`, `IN_TESTING`, `PUBLISHED`, `DEPRECATED`), `published_at`, `published_by`.
3. **`FormulaTestCase`**: Cenários de teste associados a uma versão para garantir integridade.
   * Campos: `id` (UUID), `formula_version_id` (UUID), `description`, `inputs` (JSONB com valores simulados), `expected_output` (numérico), `last_run_passed` (boolean), `last_run_at`.
4. **`FormulaExecution`**: Registro imutável de execução para fins de auditoria acadêmica.
   * Campos: `id` (UUID), `tenant_id` (UUID), `formula_version_id` (UUID da versão exata executada), `context_reference` (identificador do contexto, ex: id do aluno/diário), `inputs_snapshot` (JSONB com as notas exatas utilizadas), `result` (numérico calculado), `executed_at`.

---

### ADR 006: Máquina de Estados e Ciclo de Vida da Versão

* **Data:** 29/11/2026
* **Status:** Aprovado

#### Decisão
Uma versão de fórmula (`FormulaVersion`) segue um ciclo de vida rigoroso:

1. **`DRAFT` (Rascunho):**
   * Estado inicial. Permite edição irrestrita da expressão, entradas e política de arredondamento.
2. **`IN_TESTING` (Em Teste):**
   * Sintaxe e semântica estática já validadas contra o schema de `inputs`.
   * Permite cadastrar e executar casos de teste (`FormulaTestCase`).
   * Qualquer alteração na expressão retorna o estado para `DRAFT`.
3. **`PUBLISHED` (Publicada):**
   * Atingido somente após 100% dos testes associados passarem com sucesso.
   * **Imutável**: Nenhum campo da fórmula ou de seus testes pode ser modificado.
   * Versão disponível para consumo em produção.
4. **`DEPRECATED` (Depreciada):**
   * Versão descontinuada (substituída por uma versão mais recente).
   * Mantida para reexecução histórica e auditoria de cálculos passados.

---

### ADR 007: Política de Arredondamento e Precisão Decimal Explícita

* **Data:** 29/11/2026
* **Status:** Aprovado

#### Decisão
1. **Precisão e Escala:** Toda fórmula deve ter uma política explícita de arredondamento (`rounding_policy`) declarada na versão:
   * `precision`: Número de casas decimais (ex: 1 ou 2).
   * `mode`: Modo de arredondamento formal (ex: `HALF_UP` tradicional escolar, `HALF_EVEN` bancário, `FLOOR` truncamento).
2. **Execução sem ponto flutuante binário:** Cálculos que envolvem notas utilizam representação decimal com escala definida (`BigDecimal` / ponto fixo) para evitar erros de aproximação de ponto flutuante binário (`IEEE 754`).


---

### ADR 008: Especificação e Padrões da API REST

* **Data:** 29/11/2026
* **Status:** Aprovado

#### Decisão
1. **Contratos Documentados:** A especificação formal dos endpoints da plataforma foi definida no arquivo `API_SPECIFICATION.md` na raiz do projeto.
2. **Separação de Papéis:**
   * Endpoints de **Gestão e Studio**: Criação, validação sintática/semântica, simulação e suíte de testes.
   * Endpoints de **Execução Oficial**: Consumo pelo ERP com geração de registro imutável de auditoria (`POST /execute` e `POST /execute-batch`).
3. **Multi-tenancy:** Identificado via header HTTP padrão `X-Tenant-ID`, permitindo isolamento de dados entre diferentes instituições e acesso compartilhado a modelos oficiais (`origin_template_id`).


---

### ADR 009: Evolução Técnica do Calculation Engine (`grade-engine`)

* **Data:** 29/11/2026
* **Status:** Aprovado

#### Contexto
Para atender às necessidades da Academic Formula Platform (validação estática, rigor aritmético, flexibilidade para usuários e tratamento de notas ausentes), o motor Java precisa de evoluções pontuais sem quebrar a API pública legada.

#### Decisão
1. **Extração Pública de Identificadores:**
   * O motor expõe o método `extrairVariaveis(String formula)` e inclui o `Set<String>` de variáveis no retorno de `ResultadoValidacao.Valida`.
   * Paridade no `validador.js` incluindo `variaveis: [...]` para feedback instantâneo no Formula Studio.
2. **Case-Insensitivity de Funções e Palavras-Chave:**
   * Funções e condicionais podem ser invocadas em maiúsculas ou minúsculas (ex: `MEDIA`, `media`, `SE`, `se`, `IF`, `if`, `MIN`, `min`, `MAX`, `max`).
3. **Aritmética de Alta Precisão com `BigDecimal` e Arredondamento:**
   * Criação do record `PoliticaArredondamento(int precisao, RoundingMode modo)`.
   * Suporte a avaliação decimal exata via `BigDecimal`, evitando desvios de precisão de ponto flutuante binário (`double`).
   * Preservação da API baseada em `double` para retrocompatibilidade.
4. **Tratamento de Notas Opcionais:**
   * Inclusão da função `COALESCE(variavel, valor_se_ausente)` / `PADRAO(variavel, valor_se_ausente)` para tratar cenários como recuperação anual ou avaliações facultativas sem lançar exceção de variável inexistente.


---

### ADR 010: Isolamento de Funções em Pacote Próprio e Catálogo Extensível

* **Data:** 29/11/2026
* **Status:** Aprovado

#### Contexto
Anteriormente, o suporte a funções embutidas (`media`, `if`/`se`, `min`, `max`, `coalesce`, `round`) estava disperso em declarações `switch` rígidas dentro de `Parser.java`, `Avaliador.java` e `AvaliadorDecimal.java`. Essa abordagem violava o princípio Aberto/Fechado (OCP), dificultava a criação de novas funções matemáticas e impedia que a plataforma consultasse metadados (como aridade e documentação) dinamicamente.

#### Decisão
1. **Pacote Dedicado:** Criar o pacote `com.gradeengine.funcoes` para abrigar todas as definições e implementações de funções.
2. **Interface `Funcao`:** Cada função implementa um contrato próprio definindo:
   * Nome canônico e aliases alternativos (ex: `"se"` e `["if"]`).
   * Aridade mínima e máxima.
   * Método de avaliação recebendo argumentos em AST (`List<Expr>`), contexto e despachante de avaliação (permitindo avaliação *eager* para matemáticas ou *lazy/curto-circuito* para condicionais e tratamento de nulos).
3. **Catálogo Central (`CatalogoDeFuncoes`):** Registro singleton/estático com busca $O(1)$ case-insensitive. O `Parser` valida a existência e a aridade através do catálogo, eliminando `switch-cases` manuais.
4. **Metadados para Formula Studio:** A plataforma pode expor via API o catálogo de funções disponíveis com aridades e descrições para auto-complete e tooltips no editor.


---

### ADR 011: Escopo da Prova de Conceito (PoC) da Academic Formula Platform

* **Data:** 29/11/2026
* **Status:** Aprovado

#### Contexto
A fase atual é uma prova de conceito (PoC) para demonstrar a governança de fórmulas, ciclo de vida (`DRAFT` $\rightarrow$ `PUBLISHED`), auditoria e execução determinística.

#### Decisão
1. **Sem Multi-Tenancy na PoC:**
   * O isolamento multi-tenant (`tenant_id`) é omitido nesta fase para focar na mecânica essencial do ciclo de vida, testes mandatórios e auditoria. As entidades referenciam diretamente o código único da fórmula.
2. **Arquitetura da Camada da Plataforma (`com.gradeengine.platform`):**
   * **Domínio:** `Formula`, `FormulaVersion`, `FormulaTestCase`, `FormulaExecution`.
   * **Repositórios em Memória:** Repositórios desacoplados via interfaces, permitindo substituição transparente por PostgreSQL/JPA futuramente.
   * **Serviços de Governança:**
     * `ValidadorDeContrato`: cruza os identificadores extraídos da AST via `grade-engine` com as variáveis declaradas no schema.
     * `HarnessDeTestes`: executa os casos de teste antes de permitir publicação.
     * `ServicoCicloDeVida`: garante imutabilidade de versões publicadas.
     * `ServicoDeExecucao`: executa e registra o snapshot completo para fins de auditoria.
   * **Servidor HTTP REST:** Endpoints HTTP leves baseados na especificação `API_SPECIFICATION.md` com serialização Jackson.


---

### ADR 012: Modularização Maven (`engine` puro vs `formula-platform` Spring Boot)

* **Data:** 29/11/2026
* **Status:** Aprovado

#### Contexto
Para manter o Calculation Engine estritamente determinístico, leve e livre de acoplamento com frameworks web/infraestrutura, é necessário separar o repositório em dois módulos Maven independentes.

#### Decisão
1. **Estrutura Multi-Módulo Maven:**
   * **`grade-engine` (Módulo Engine):** Biblioteca de cálculo pura (lexer, parser, AST, catálogo de funções, avaliadores, contexto e I/O leve). Não possui qualquer dependência com Spring Boot.
   * **`formula-platform` (Módulo Plataforma):** Aplicação Spring Boot (Spring Web, DI, validação, serviços de ciclo de vida e controladores REST) que consome `grade-engine` como dependência Maven.
2. **Framework da Plataforma:**
   * Utilizar **Spring Boot 3** (compatível com Java 21) no módulo `formula-platform` para expor a API REST, gerenciar beans e injeção de dependências.
3. **Preservação dos Contratos:**
   * Todos os contratos definidos em `API_SPECIFICATION.md` permanecem válidos.

---

### ADR 013: Formula Studio (Interface Web Interativa e Paridade com Motor Canônico)

* **Data:** 29/11/2026
* **Status:** Aprovado

#### Contexto
A experiência de autoria e governança de fórmulas acadêmicas requer uma interface visual interativa (Formula Studio) que permita:
1. Cadastrar e visualizar fórmulas e metadados.
2. Definir o dicionário de variáveis de entrada (inputs schema) e política de arredondamento.
3. Editar a expressão com autocompletion, feedback sintático instantâneo e validação de contrato estático.
4. Gerenciar a bateria de casos de teste (adicionar, listar, excluir).
5. Executar o Test Harness com feedback visual dos Quality Gates.
6. Realizar simulações interativas determinísticas e auditoria de versões.

#### Decisão
1. **Arquitetura da UI (Single Page Application híbrida):**
   * Implementada em HTML5 / CSS3 / JavaScript moderno, sem dependências externas pesadas de build.
   * Empacotada nativamente dentro do Spring Boot em `formula/src/main/resources/static/index.html` (servida na raiz `/`) e sincronizada em `docs/index.html` para suporte a GitHub Pages / documentação estática.
2. **Integração com o Backend Canônico:**
   * A UI consome diretamente os endpoints REST da plataforma (`/api/v1/formulas/...`), habilitando CORS e detecção dinâmica de conectividade com a API.
   * Em conformidade estrita com o item 5 do `AGENTS.md` (Harness Único e Canônico), a execução de testes oficiais, simulações e aprovação de qualidade é sempre delegada ao `Calculation Engine` no Spring Boot.
3. **Validação Instantânea no Navegador:**
   * Utiliza `validador.js` no cliente para análise léxica, sintática, visualização de AST e detecção automática de variáveis em tempo real enquanto o usuário digita.
4. **Carga Inicial de Demonstração (`DemoDataInitializer`):**
   * Configuração de componente `CommandLineRunner` que inicializa fórmulas de exemplo (`MEDIA_ANUAL` e `MEDIA_PONDERADA_GRADUACAO`) com casos de teste caso o repositório em memória esteja vazio, garantindo que o Studio esteja imediatamente funcional ao iniciar a aplicação.

---

### ADR 014: Unificação em Módulo Único e Organização Estruturada por Pacotes

* **Data:** 29/11/2026
* **Status:** Aprovado (substitui a separação multi-módulo do ADR 012)

#### Contexto
A divisão física em multi-módulos Maven (`engine/` e `formula/`) trouxe fricção desnecessária para a PoC e para a rotina de desenvolvimento diário (necessidade de parâmetros como `-pl formula -am`, complexidade de resolução de artefatos locais no reator e erros de plugin lookup no Maven). A visão arquitetural do projeto descrita em `academic-formula-platform.md` preconiza separação de responsabilidades e organização clara, que pode ser alcançada com excelência através da segregação lógica de pacotes dentro de um **único JAR executável**.

#### Decisão
1. **Projeto Maven Único (`academic-formula-platform`):**
   * Eliminados os diretórios de subprojetos `engine/` e `formula/`.
   * Um único `pom.xml` na raiz do repositório, com `packaging: jar`, gerando um artefato consolidado executável.
   * Suporte nativo a execução simplificada com `./mvnw spring-boot:run` ou `java -jar target/academic-formula-platform-0.1.0.jar`.
2. **Organização Lógica de Pacotes:**
   * **`com.gradeengine.engine`**:
     * `lexer/`: Lexer, tokens e erros léxicos.
     * `parser/`: Parser e builders de expressão.
     * `ast/`: Definições da Árvore Sintática Abstrata (`Expr`).
     * `validator/`: Validador de expressões.
     * `interpreter/`: Avaliadores (`AvaliadorDecimal`, `GradeEngine`, `PoliticaArredondamento`, contexto).
     * `functions/`: Interface `Funcao`, catálogo e implementações OCP.
     * `io/`: Leitores de contexto (JSON/CSV) e avaliação em lote.
   * **`com.gradeengine.formula`**:
     * `domain/`: Entidades de governança (`Formula`, `FormulaVersion`, `FormulaTestCase`, `DefinicaoInput`, `FormulaExecution`).
     * `application/`: Serviços de validação, testes, ciclo de vida e execução.
     * `infrastructure/persistence/`: Repositórios de dados em memória.
     * `config/`: Carga de dados de demonstração (`DemoDataInitializer`).
   * **`com.gradeengine.api`**:
     * Controladores REST (`FormulaController`).
   * **`com.gradeengine`**:
     * Classe principal da aplicação (`AcademicFormulaApplication` e `Main`).
3. **Consistência e Facilidade Operacional:**
   * Elimina completamente a dependência de flags do reator (`-am`, `-pl`).
   * Mantém 100% dos testes unitários e de integração passando em um único comando `./mvnw test`.

---

### ADR 015: Monorepo com Frontend Angular 20 (Signals First) e Guia Interativo de Fórmulas

* **Data:** 29/11/2026
* **Status:** Aprovado

#### Contexto
Com a maturidade da API Spring Boot e da DSL do Grade Engine, identificou-se a necessidade de:
1. Uma estrutura **monorepo** dedicada, separando a aplicação frontend moderna em sua própria pasta (`frontend/`), utilizando o framework **Angular 20** com a arquitetura reativa moderna **Signals First**.
2. Correção de paridade de campos de schema (`DefinicaoInput`), evitando valores `undefined` em interfaces visuais através do suporte bilíngue (`tipo`/`type`, `obrigatorio`/`required`, `descricao`/`description`).
3. Uma tela/aba dedicada a documentação educacional, ensinando aos operadores como montar expressões, usar operadores matemáticos/lógicos e aplicar o catálogo completo de funções com receitas práticas do mundo real.

#### Decisão
1. **Estrutura Monorepo e Angular 20 Signals First (`frontend/`):**
   * Configurado o diretório `frontend/` com Angular 20 standalone:
     * Arquitetura reativa baseada em `signal()` e `computed()` para todo o gerenciamento de estado e derivações (fórmulas, versões, expressão, validação léxica/sintática instantânea, schema, simulação e suíte de testes).
     * Controle de fluxo moderno nos templates (`@if`, `@else`, `@for`, `@switch`, `@case`), eliminando a necessidade de diretivas legadas (`*ngIf`, `*ngFor`).
     * `FormulaService`: cliente HTTP tipado para consumo de todas as rotas da API REST do Spring Boot.
     * Design System escuro com tipografia moderna e feedback visual imediato.
2. **Correção de Serialização de Inputs:**
   * Adicionadas anotações `@JsonProperty` em `DefinicaoInput` e tratamento no `FormulaController` para suportar tanto os contratos legados em português quanto em inglês, eliminando qualquer exibição de `undefined`.
3. **Guia e Receitas de Fórmulas:**
   * Adicionada a aba **Guia de Fórmulas & Funções** tanto no frontend Angular quanto no Formula Studio embutido, documentando:
     * Operadores aritméticos e comparadores.
     * Catálogo detalhado (`MEDIA`, `SE`, `MIN`, `MAX`, `COALESCE`, `ARRED`).
     * Receitas reais (recuperação anual, média ponderada universitária, melhores 2 de 3, substitutiva condicional) com atalho interativo para carregar diretamente no editor DSL.

---

### ADR 016: Unificação da Tela de Regras, Expressão e Simulador Interativo

* **Data:** 29/11/2026
* **Status:** Aprovado

#### Contexto
Anteriormente, o operador necessitava alternar entre abas distintas ("Regras & Expressão" e "Simulador Interativo") durante o ciclo iterativo de modelagem de uma fórmula acadêmica. Isso gerava fricção cognitiva e atrasava o feedback imediato ao testar variações de notas para a expressão sob edição.

#### Decisão
1. **Unificação na Tela Principal ("Regras, Expressão & Simulador"):**
   * Agrupamento visual e funcional do Dicionário de Entradas (Schema), Política de Arredondamento, Editor DSL e do **Simulador Interativo** na mesma tela.
   * O painel do simulador foi incorporado diretamente abaixo do editor de expressão, dispondo de entradas dinâmicas geradas a partir do schema e display de destaque da nota final calculada.
2. **Reatividade Imediata via Signals:**
   * A alteração de valores de entrada na simulação aciona reavaliação instantânea via motor determinístico Spring Boot sem alertas invasivos de interface.
   * Abertura direta de receitas do catálogo de fórmulas direciona o operador para a tela unificada, permitindo edição e teste de simulação imediatos.
3. **Paridade com a Interface Estática:**
   * Atualizado tanto o frontend Angular 20 (`frontend/`) quanto o Formula Studio embutido no Spring Boot (`src/main/resources/static/index.html` e `docs/index.html`).

---

### ADR 017: Edição Contínua de Rascunhos, Remoção Imutável de Schema e Simulação Dinâmica

* **Data:** 29/11/2026
* **Status:** Aprovado

#### Contexto
Durante o refinamento iterativo no Formula Studio, foram identificadas duas limitações de usabilidade e contrato:
1. **Remoção de Variáveis do Schema:** A exclusão de um campo de entrada pelo botão `&times;` sofria mutação em memória sem clonagem imutável do objeto nos Signals do Angular e não possuía rota HTTP `PUT` no backend para persistir alterações em rascunhos existentes.
2. **Desacoplamento do Simulador:** Ao alterar o texto da fórmula no editor ou selecionar outra fórmula no dropdown, o endpoint `/simulate` continuava avaliando a expressão estática salva no repositório da versão, ignorando o rascunho em edição pelo usuário.

#### Decisão
1. **Contrato REST para Edição de Rascunho (`PUT /api/v1/formulas/{code}/versions/{version}`):**
   * Exposto endpoint explícito `PUT` para atualizar expressão, schema de inputs e política de arredondamento de versões em estado `DRAFT`.
   * Atualizado `POST` para atuar como upsert seguro caso a versão enviada já exista em modo rascunho, bloqueando alterações apenas se estiver `PUBLISHED` ou `DEPRECATED`.
2. **Simulação Dinâmica com Fallback Transparente:**
   * O endpoint `POST /{code}/versions/{version}/simulate` agora aceita parâmetros opcionais `expression` e `rounding_policy` no corpo da requisição. Se informados, o cálculo determinístico é executado imediatamente sobre a expressão digitada em tempo real no editor.
3. **Reatividade Signals First no Frontend Angular 20:**
   * Implementada clonagem imutável ao remover ou adicionar entradas no schema (`{ ...v.inputsSchema }`), garantindo que os Signals derivados (`schemaKeys`, `simInputs`) reajam instantaneamente.
   * `aoMudarExpressao()` dispara simulação automática assim que a sintaxe estiver válida.
   * `selecionarFormula()` e `selecionarVersaoObj()` sincronizam simultaneamente o editor, o schema e o simulador para a fórmula e versão ativas.
4. **Sincronização com o Formula Studio Estático:**
   * Replicado o mesmo comportamento nos arquivos `src/main/resources/static/index.html` e `docs/index.html`.

---

### ADR 018: Publicação do Formula Studio (Angular 20) no GitHub Pages com Modo Híbrido Client-Side

* **Data:** 29/11/2026
* **Status:** Aprovado

#### Contexto
O GitHub Pages serve apenas arquivos estáticos e não executa containers ou processos Java/Spring Boot. Para disponibilizar uma demonstração pública, interativa e imediata do Formula Studio (Angular 20 Signals First) sem depender de servidores com *cold start*, era necessário permitir que a aplicação operasse de forma autônoma no navegador quando desconectada da API, mantendo a capacidade de se conectar ao backend Spring Boot oficial sempre que disponível.

#### Decisão
1. **Avaliador Determinístico Client-Side em `validador.js`:**
   * Adicionada a função `avaliarFormula(formula, inputs, roundingPolicy)` diretamente sobre a mesma AST produzida pelo `Lexer` e `Parser` do `validador.js`, preservando paridade de sintaxe, aliases (`SE`/`IF`, `COALESCE`/`PADRAO`, `ARRED`/`ROUND`) e modos de arredondamento (`HALF_UP`, `HALF_EVEN`, `DOWN`, `CEILING`, `FLOOR`).
   * Adicionado também o alias `arred` em `FuncaoRound.java` no motor Java para paridade estrita.
2. **Modo Híbrido & Persistência em `localStorage` no Angular 20:**
   * Quando conectado à API Spring Boot, todas as simulações, testes e publicações utilizam exclusivamente o motor determinístico canônico em Java (`BigDecimal`).
   * Quando offline (ex: GitHub Pages), o Formula Studio alterna automaticamente para o **Modo Standalone (Client-Side)**, executando simulações e Quality Gates localmente e persistindo fórmulas, versões, schemas e casos de teste no `localStorage` (com botão para restaurar os dados de demonstração).
   * Adicionado modal clicável no indicador de conexão do cabeçalho para que o usuário informe qualquer URL de backend Spring Boot (local ou em nuvem, como Render/Fly.io).
3. **Build Angular 20 Direto para `docs/` (GitHub Pages):**
   * Criada a configuração `gh-pages` em `frontend/angular.json` e o script `npm run build:gh-pages` (`--base-href ./`, `outputPath: ../docs`), acompanhado de `docs/.nojekyll`.

---

### ADR 019: Dockerização Multi-Stage e Orquestração com Docker Compose

* **Data:** 29/11/2026
* **Status:** Aprovado

#### Contexto
Para facilitar a execução local e em ambientes isolados sem exigir instalação prévia de JDK 21, Maven ou Node.js 20, era necessário containerizar o backend Spring Boot e o frontend Angular 20 com orquestração unificada.

#### Decisão
1. **Backend (`Dockerfile` na raiz):**
   * Build *multi-stage*: compilação Maven com `maven:3.9-eclipse-temurin-21-alpine` (com cache de dependências via `dependency:go-offline`) e imagem final enxuta `eclipse-temurin:21-jre-alpine` executando com usuário não-root (`appuser`) e `HEALTHCHECK` nativo.
2. **Frontend (`frontend/Dockerfile` + `frontend/nginx.conf`):**
   * Build *multi-stage*: compilação Angular 20 em `node:20-alpine` e serviço estático via `nginx:1.27-alpine` com fallback de rotas SPA e proxy reverso `/api/` encaminhando para `http://backend:8080/api/`.
3. **Orquestração (`docker-compose.yml`):**
   * Sobe `backend` (porta `8080`) e `frontend` (porta `4200`) em rede dedicada, iniciando o frontend apenas após o `healthcheck` do backend estar saudável (`condition: service_healthy`).
4. **Detecção Inteligente de API no Frontend:**
   * Atualizado `FormulaService` para usar `/api/v1/formulas` (proxy Nginx) quando hospedado em servidor Docker/remoto, `http://localhost:8080/api/v1/formulas` em desenvolvimento local e modo *standalone client-side* no GitHub Pages (`*.github.io`).

---

### ADR 020: Evolução da DSL Acadêmica (Operadores Lógicos `E`/`OU` e Funções `SOMA`, `LIMITAR`, `MEDIA_MAIORES`)

* **Data:** 01/12/2026
* **Status:** Aprovado

#### Contexto
Regras acadêmicas reais frequentemente combinam múltiplos critérios em uma única decisão (por exemplo, nota mínima **E** frequência mínima de 75%) e utilizam operações pedagógicas recorrentes como soma de atividades, limitação de teto/piso (evitar nota > 10 após bônus) e descarte das menores provas.

#### Decisão
1. **Operadores Lógicos Compostos (`E`/`AND`/`&` e `OU`/`OR`/`|`):**
   * Adicionados nós `Expr.LogicoE` e `Expr.LogicoOu` na AST com precedência padrão (`OU` < `E` < comparações).
   * `FuncaoSe` passa a avaliar recursivamente condições compostas com avaliação *short-circuit*.
2. **Novas Funções no Catálogo OCP (`com.gradeengine.engine.functions`):**
   * `FuncaoSoma` (`SOMA`, alias `SUM`): soma aritmética de N argumentos.
   * `FuncaoLimitar` (`LIMITAR`, alias `CLAMP`): limita valor ao intervalo `[min, max]`.
   * `FuncaoMediaMaiores` (`MEDIA_MAIORES(n, ...)`): calcula a média das `n` maiores notas fornecidas.
3. **Paridade Estrita com `validador.js`:**
   * Todos os operadores lógicos e novas funções foram espelhados no lexer, parser e avaliador client-side em `validador.js`, validados em Java (87 testes) e Node.js.

---

### ADR 021: Explicabilidade Pedagógica — Memorial de Cálculo (Execution Trace) e Análise de Meta ("Quanto Falta?")

* **Data:** 01/12/2026
* **Status:** Aprovado

#### Contexto
Em ambientes escolares e universitários, retornar apenas o número final da nota não basta para transparência pedagógica: coordenação, docentes e estudantes precisam compreender exatamente *como* a nota foi composta (especialmente em regras condicionais com recuperação/frequência) e simular *quanto falta tirar* em uma avaliação pendente para atingir a média de aprovação.

#### Decisão
1. **Memorial de Cálculo (Execution Trace):**
   * Criados os records `PassoDeCalculo` e `ResultadoSimulacao` em `com.gradeengine.engine.interpreter` e o método `AvaliadorDecimal.avaliarComTrilha(...)` / `GradeEngine.avaliarDecimalComTrilha(...)` (preservando retrocompatibilidade dos métodos existentes).
   * `POST /api/v1/formulas/{code}/versions/{version}/simulate` passa a retornar `{ "result": ..., "steps": [...] }` detalhando cada função, decisão condicional (`VERDADEIRO`/`FALSO`), operação aritmética e arredondamento final.
2. **Análise de Meta ("Quanto Falta para Passar?"):**
   * Criado `ResultadoMeta` e o endpoint `POST /api/v1/formulas/{code}/versions/{version}/target`, que avalia deterministicamente o intervalo `[min, max]` do schema com precisão `0.1` usando o próprio `GradeEngine` e a política de arredondamento ativa, informando se a meta já foi atingida, qual a nota mínima necessária ou se é inalcançável.
3. **Paridade Client-Side e Interface Angular 20:**
   * Espelhados `passos` em `avaliarFormula(...)` e `calcularNotaNecessaria(...)` no `validador.js` para funcionamento completo no GitHub Pages.
   * Integrados no card do Simulador Interativo do Angular 20 Signals First, além da atualização do Guia de Fórmulas & Funções com os novos operadores lógicos e receitas práticas.

---

### ADR 022: Sintaxe Amigável Estilo Portugol (`SE ... ENTAO ... SENAO ... FIM`) e Variáveis Intermediárias (`DEFINIR`)

* **Data:** 01/12/2026
* **Status:** Aprovado

#### Contexto
Os operadores finais da plataforma (coordenação pedagógica e secretaria escolar) geralmente não têm formação em programação. Expressões com múltiplos parênteses aninhados e subexpressões repetidas (`SE(MEDIA(N1, N2) >= 6, MEDIA(N1, N2), ...)`) aumentam a chance de erro humano e dificultam a leitura.

#### Decisão
1. **Variáveis Intermediárias Puras (`DEFINIR nome = expressao`):**
   * Adicionado o nó `Expr.Bloco(List<Atribuicao> declaracoes, Expr resultado)` na AST, avaliado sobre uma cópia isolada do `ContextoDeCalculo` (preservando pureza e determinismo absoluto).
   * `Expr.variaveisReferenciadas(...)` desconsidera variáveis locais declaradas com `DEFINIR`, evitando falsos alertas de variáveis ausentes no Schema.
   * No Memorial de Cálculo, cada declaração `DEFINIR` é registrada como passo explícito do tipo `VARIAVEL`.
2. **Bloco Condicional Estilo Portugol (`SE ... ENTAO ... SENAO ... [FIM]`):**
   * Suporte a `ENTAO`/`ENTÃO`, `SENAO`/`SENÃO`, `FIM`/`FIM_SE` (opcional em expressões simples) e encadeamento `SENAO SE`.
   * Traduzido no `Parser` diretamente para o mesmo nó `Expr.Funcao("se", ...)`, mantendo 100% de retrocompatibilidade com `SE(cond, v, f)` e `IF(...)`.
   * Adicionado alias `SE_VAZIO(...)` em `FuncaoCoalesce` para maior naturalidade em português.
3. **Paridade Total com `validador.js` e Formula Studio:**
   * Espelhado integralmente no `validador.js` (corrigindo também o avanço de cursor em `=`/`!`) e documentado no Guia de Fórmulas e chips do editor Angular 20.

---

### ADR 023: Padronização da Função de Valor Ausente para `SE_VAZIO` (`FuncaoSeVazio`)

* **Data:** 01/12/2026
* **Status:** Aprovado

#### Contexto
Para tornar a DSL consistente e amigável a operadores não técnicos (coordenação pedagógica e secretaria), decidiu-se remover o jargão SQL `COALESCE` e o alias intermediário `PADRAO`, padronizando a função de tratamento de notas ausentes exclusivamente como `SE_VAZIO`.

#### Decisão
1. **Motor Java (`com.gradeengine.engine.functions`):**
   * Renomeada `FuncaoCoalesce` para `FuncaoSeVazio`, com `nome()` retornando `"se_vazio"` e sem aliases legados, registrada no `CatalogoDeFuncoes`.
2. **Paridade JS & Formula Studio:**
   * Atualizados `validador.js`, `DemoDataInitializer`, testes automatizados, workflows de CI, READMEs e o Formula Studio Angular 20 (`docs/`).

---

### ADR 024: Swagger UI, Contratos de Repositório com Spring Data JPA/H2, UX de Produto e Shadow Run Pedagógico

* **Data:** 01/12/2026
* **Status:** Aprovado

#### Contexto
Para aproximar a plataforma de uso real por equipes acadêmicas e integrações externas, foram identificadas quatro evoluções complementares:
1. Consistência em português nos nomes/aliases da DSL (`ARRED`, `MINIMO`/`MÍNIMO`, `MAXIMO`/`MÁXIMO`).
2. Desacoplamento da camada de persistência em interfaces de contrato com suporte imediato a H2 + Spring Data JPA e documentação interativa OpenAPI/Swagger.
3. Melhorias de UX no Formula Studio (substituição de `alert()` por Toasts reativos, inserção de variáveis por clique no Schema e exportação de Ata de Governança).
4. Capacidade de medir o impacto pedagógico antes de promover uma nova versão da fórmula (*Shadow Run*).

#### Decisão
1. **DSL PT-BR:** `FuncaoRound` assume `"arred"` como nome canônico (mantendo `"round"` como alias); `FuncaoMin` e `FuncaoMax` recebem aliases `"minimo"`/`"mínimo"` e `"maximo"`/`"máximo"`, com paridade no `validador.js`.
2. **Contratos de Repositório + H2 + Swagger:**
   * `FormulaRepository`, `FormulaVersionRepository`, `FormulaTestCaseRepository` e `FormulaExecutionRepository` foram convertidos em **interfaces de contrato**, implementadas por adaptadores JPA (`infrastructure/persistence/jpa/`) sobre **H2** (`MODE=PostgreSQL`), com console em `/h2-console`.
   * Adicionado `springdoc-openapi-starter-webmvc-ui` expondo Swagger UI em `/swagger-ui.html`.
3. **UX & Governança no Angular 20:**
   * Implementado sistema de Toasts com Signals, clique-para-inserir nas variáveis do Schema e exportação de Ata de Governança em Markdown (`.md`) e JSON (`.json`).
4. **Shadow Run Pedagógico:**
   * Adicionado comparador de impacto entre Versão Base e Versão Candidata (ou expressão do editor) sobre turma sintética de 10 perfis, exibindo KPIs de alunos que subiram, caíram ou mudaram de situação (Aprovado/Reprovado).

---

### ADR 025: Facilidades de Linguagem (`//`, `%`, `NAO`) e Função `MEDIA_PONDERADA`

* **Data:** 01/12/2026
* **Status:** Aprovado

#### Contexto
Regras reais de instituições brasileiras frequentemente utilizam pesos percentuais, comentários de resolução normativa, negação lógica e médias ponderadas sem necessidade de somar manualmente o denominador.

#### Decisão
1. **Facilidades de Linguagem (Lexer/Parser Java e JS):**
   * **Comentários de linha (`// ...`):** ignorados até quebra de linha para documentação direta de portarias/resoluções na fórmula.
   * **Porcentagem literal (`30%` = `0.30`):** convertida diretamente no Lexer (`P1 * 30% + P2 * 70%`).
   * **Operador lógico `NAO`/`NÃO`/`NOT`:** novo nó `Expr.LogicoNao` na AST, suportado em `FuncaoSe` e no Memorial de Cálculo.
2. **Nova Função OCP com JavaDoc Obrigatório (`com.gradeengine.engine.functions`):**
   * `FuncaoMediaPonderada` (`MEDIA_PONDERADA(n1, p1, n2, p2, ...)`): calcula média ponderada somando os pesos automaticamente no denominador.
3. **Paridade Estrita:** todas as facilidades e `MEDIA_PONDERADA` foram espelhadas no `validador.js`, no Editor DSL e no Guia de Fórmulas do Angular 20 (`docs/`).

---

### ADR 026: Palavra-chave Opcional `RETORNAR` no Portugol e Aliases `MAIOR` / `MENOR`

* **Data:** 01/12/2026
* **Status:** Aprovado

#### Contexto
Em regras acadêmicas multirramos com `DEFINIR` e `SE ... ENTAO ... SENAO SE ... FIM`, coordenadores pedagógicos se beneficiam de uma marcação explícita indicando qual expressão encerra cada ramo ou bloco de cálculo. Além disso, o vocabulário natural em português utiliza frequentemente `MAIOR(...)` e `MENOR(...)` para comparações como prova substitutiva ou exame final.

#### Decisão
1. **Palavra-chave Opcional `RETORNAR` (Zero Overhead na AST):**
   * Adicionado `TipoToken.RETORNAR` (`RETORNAR` / `retornar`) no `Lexer` Java e no `validador.js`.
   * Consumido opcionalmente em `Parser.bloco()` imediatamente antes da expressão resultante, exigindo que haja uma expressão válida em seguida (rejeitando `RETORNAR` vazio antes de `SENAO`, `FIM` ou fim da fórmula).
   * Como `bloco()` é compartilhado pelo nível raiz e pelos ramos `ENTAO` e `SENAO`, `RETORNAR` funciona de forma uniforme tanto após `DEFINIR` quanto dentro de cada ramo condicional, mantendo total retrocompatibilidade com fórmulas sem `RETORNAR`.
2. **Aliases `MAIOR` e `MENOR`:**
   * `FuncaoMax` passa a aceitar `"maior"` e `FuncaoMin` passa a aceitar `"menor"` (com JavaDocs atualizados e paridade estrita no `validador.js`).
3. **Formula Studio & GitHub Pages (`docs/`):**
   * Adicionado atalho `RETORNAR` na barra do Editor DSL, documentação na seção Portugol e a Receita #9 completa de fechamento semestral no Guia de Fórmulas.

---

### ADR 027: Ciclo de Higiene Arquitetural, Unificação do Avaliador, DTOs REST e Modularização Frontend

* **Data:** 01/12/2026
* **Status:** Aprovado

#### Contexto
Após a consolidação das capacidades da DSL e da plataforma de governança, uma auditoria do codebase identificou oportunidades de limpeza e redução de acoplamento/duplicação sem alterar contratos externos.

#### Decisão
1. **Isolamento Estrito de Pacotes e Eliminação de Wildcards (`src/test` e `src/main`):**
   * Removidas mais de 600 importações wildcard (`import com.gradeengine.*.*;`) herdadas da separação inicial de pacotes.
   * Garantido que `com.gradeengine.engine` possua **zero** dependências para `com.gradeengine.api` ou `com.gradeengine.formula`.
2. **Unificação de `AvaliadorDecimal` e Polimorfismo de Rastreamento (OCP):**
   * Unificados os fluxos `avaliar` e `avaliarRastreado` em `AvaliadorDecimal.avaliarInterno(...)` (com coletor `List<PassoDeCalculo>` opcional), eliminando código duplicado e garantindo semântica idêntica entre produção e simulação.
   * Extraído o método default `Funcao.avaliarDecimalComTrilha(...)` (sobrescrito em `FuncaoSe`), removendo o `if ("se".equals(fn))` embutido em `AvaliadorDecimal`.
3. **Contratos REST Tipados (`FormulaDtos`) e `ApiExceptionHandler`:**
   * Substituído o parsing manual de `JsonNode` em `FormulaController` por `records` imutáveis em `FormulaDtos` com `@JsonAlias` (mantendo compatibilidade total com `snake_case` e `camelCase` e enriquecendo automaticamente o schema OpenAPI/Swagger).
   * Centralizado o tratamento HTTP 400/422 em `ApiExceptionHandler` (`@RestControllerAdvice`) e removida a injeção direta de repositórios no controller em favor dos Application Services.
4. **Modularização do Formula Studio (Angular 20):**
   * `AppComponent` reduzido de 1.285 para ~1.000 linhas com a extração de `ToastService` (notificações com Signals), `OfflineStoreService` (persistência `localStorage` e dados demo) e `GovernanceService` (especificação formal, Ata `.md`/`.json` e Shadow Run com avaliador injetado, testável sem DOM).
   * Aba de documentação extraída para o componente standalone `GuiaFormulasComponent` (`OnPush`, comunicação via `output<string>()`).
   * Estilos movidos de `app.component.css` para `styles.css` global, permitindo reuso pelos subcomponentes sem duplicação.
   * `app.component.spec.ts` (scaffold quebrado do CLI) substituído por testes reais do componente e dos três serviços.
5. **Suíte Nativa `validador.test.js` e Checagem de Sincronia no CI:**
   * Criada suíte de testes automatizados em `validador.test.js` com `node --test` (zero dependências externas), cobrindo paridade gramatical, aliases, Portugol (`DEFINIR`, `SE`, `RETORNAR`), políticas de arredondamento, simulador de meta, memorial de cálculo e proteção de profundidade máxima.
   * Incluída asserção automática de sincronia garantindo que `frontend/public/validador.js`, `src/main/resources/static/validador.js` e `docs/validador.js` sejam idênticos ao `validador.js` raiz, integrada ao workflow `.github/workflows/ci.yml`.

---

### ADR 028: Remoção do Motor Legado `double` (`Avaliador` / `avaliarDouble`)

* **Data:** 02/12/2026
* **Status:** Aprovado

#### Contexto
Como as APIs ainda não possuem consumidores externos legados, manter o avaliador paralelo em ponto flutuante (`Avaliador.java`, `Funcao.StepDouble` e `avaliarDouble` nas 10 implementações de funções) gerava duplicação de código em toda nova função adicionada à DSL.

#### Decisão
1. **Remoção Completa do Avaliador Legado `double`:**
   * Removida a classe `Avaliador.java`, a interface `Funcao.StepDouble` e os métodos `avaliarDouble` / `avaliarCondicaoDouble` de todas as classes `Funcao*`.
   * `GradeEngine.avaliar(...)` passa a delegar diretamente para `AvaliadorDecimal.avaliar(...)`, garantindo motor único e determinístico em `BigDecimal`.
2. **Testes e Governança:**
   * `AvaliadorTest` migrado para validar `AvaliadorDecimal` diretamente, preservando todos os 17 cenários de teste.
   * Removida a diretriz de preservação de retrocompatibilidade de `AGENTS.md`.

---

### ADR 029: Construtor Visual de Fórmulas (Portugol Visual) com Round-trip via AST e `@angular/cdk/drag-drop`

* **Data:** 02/12/2026
* **Status:** Aprovado

#### Contexto
Embora a sintaxe Portugol tenha aproximado a DSL de coordenadores pedagógicos, usuários não técnicos ainda dependiam exclusivamente de um editor de texto puro. Era necessário oferecer uma experiência gráfica guiada sem quebrar a string DSL como fonte única da verdade para versionamento, auditoria e motor `BigDecimal` em Java.

#### Decisão
1. **Arquitetura Bidirecional sobre AST (`DSL ↔ AST ↔ Modelo Visual`):**
   * O `validador.js` passa a expor a `ast` em `validarFormula(...)` (incluindo flag `porcentagem: true` em literais `%`) e uma `trilha` estruturada por caminho da árvore (`variaveis`, `condicoes`, `caminhosAtivos`) em `avaliarFormula(...)`.
   * O serviço `FormulaVisualMapperService` traduz `AST ↔ VisualFormulaDoc` mantendo 100% de round-trip com todas as receitas acadêmicas, preservando comentários de cabeçalho (`//`) no campo *Nota / Portaria*, precedência aritmética e fallback seguro para *Expressão livre* quando necessário.
2. **Editor Híbrido no Formula Studio (`Visual | Código DSL | Lado a Lado`):**
   * Implementados os componentes standalone `FormulaVisualBuilderComponent`, `VisualBlockEditorComponent`, `VisualConditionEditorComponent` e `VisualExprEditorComponent` com Angular 20 Signals (`OnPush`) e `@angular/cdk/drag-drop` (alça dedicada `cdkDragHandle`) para reordenar etapas `DEFINIR`, ramos `SENAO SE`, cláusulas lógicas e argumentos/pares de funções.
   * Cada bloco exibe ao vivo os valores intermediários calculados e destaca em verde o ramo executado na simulação atual.

---

### ADR 030: Substituição do Construtor de Formulários pelo Google Blockly (`zelos`, estilo Scratch)

* **Data:** 02/12/2026
* **Status:** Aprovado

#### Contexto
O construtor visual anterior baseado em formulários/dropdowns aninhados gerava excesso de controles simultâneos na tela ("dropdown soup") em fórmulas com funções compostas. A experiência desejada é uma interface estilo **Scratch**, onde o próprio formato físico dos blocos impede erros de sintaxe e torna a leitura imediata.

#### Decisão
1. **Google Blockly com Renderer `zelos` e Tema Escuro (`gradeEngineDark`):**
   * Substituído `@angular/cdk` e os componentes de dropdowns por `blockly` utilizando o renderer `zelos` (blocos arredondados padrão Scratch 3.0) e paleta escura integrada ao Formula Studio.
   * Definidos 18 blocos customizados (`ge_formula_root`, `ge_definir`, `ge_retornar`, `ge_se_senao`, `ge_variavel`, `ge_numero`, `ge_porcentagem`, `ge_aritmetica`, `ge_comparacao`, `ge_logico_bin`, `ge_logico_nao`, `ge_fn_*`, `ge_expr_livre`) com shapes distintos para valores arredondados, condições hexagonais e fluxo em pilha/"C".
   * A categoria **Entradas** da toolbox é populada dinamicamente com as variáveis do Schema e as etapas `DEFINIR` declaradas no workspace.
2. **Round-trip Bidirecional sobre AST e Carregamento Sob Demanda (`@defer`):**
   * `ast-to-blockly.ts` e `dsl-code-generator.ts` convertem bidirecionalmente `AST ↔ Blockly JSON ↔ DSL Portugol` mantendo a string DSL como fonte única da verdade.
   * `BlocklyFormulaBuilderComponent` é carregado via `@defer (on immediate)` no Angular 20, isolando a biblioteca em um *lazy chunk* separado para preservar a leveza do bundle inicial no GitHub Pages.

---

### ADR 031: Workbench Full-Viewport Estilo Scratch Acadêmico no Formula Studio

* **Data:** 02/12/2026
* **Status:** Aprovado

#### Contexto
Com a adoção do Blockly (`zelos`), o layout anterior em cards centralizados (`max-width: 1400px` com coluna lateral de 380px e simulador abaixo) deixava o canvas de blocos estreito e com pouca altura útil.

#### Decisão
1. **Layout Workbench Full-Viewport (`studio-workbench`):**
   * Header e abas compactados em uma única faixa superior para liberar ~80px verticais extras.
   * A aba **Studio & Blocos** ocupa 100% da largura da tela (`1fr 370px`, recolhível para `1fr` via botão *Tela Cheia*), colocando o workspace Blockly à esquerda/centro com altura flexível (`calc(100vh - 96px)`) e barra de status inferior estilo IDE.
   * O painel direito funciona como **Palco & Inspetor** (semelhante ao *Stage* do Scratch): Simulador ao Vivo fixo no topo + abas `Schema & Regra`, `Passo a Passo` e `Meta` abaixo.
   * As demais abas (`Harness de Testes`, `Histórico & Auditoria`, `Guia`) preservam o container centralizado `.page-container`.
2. **Paleta Acadêmica Sóbria:**
   * Ajustados o tema escuro (`#0d141b` / `#111a22`) e as cores das categorias de blocos (`#8f6720`, `#1e5684`, `#4a3f8c`, `#116964`, `#9a5024`, `#673b7d`, `#1e6650`, `#1e5f74`) para um visual institucional sóbrio e de alto contraste.

---

### ADR 032: Simplificação e Redução de Ruído Visual no Formula Studio

* **Data:** 02/12/2026
* **Status:** Aprovado

#### Contexto
Com a evolução iterativa do Formula Studio, a interface acumulou múltiplas barras empilhadas no topo (subtítulo, pílula de conexão, barra do editor, segunda toolbar do Blockly com campo `// Nota` e chips ao vivo) e controles redundantes na coluna direita (variáveis exibidas tanto no Palco quanto no Dicionário de Entradas, botão manual `Simular`, texto técnico de metadados, bloco estático `Contexto Pedagógico` e aba `Meta`).

#### Decisão
1. **Barra Única de Editor e Canvas Blockly Limpo:**
   * Removida a segunda toolbar de `BlocklyFormulaBuilderComponent` (`// Nota`, badges `variaveisAoVivo` e botão `Ajustar`). Comentários iniciais `//` seguem preservados internamente durante o round-trip AST/Blockly.
   * Consolidados os controles `↶`, `↷`, `Organizar` e `Tela Cheia` na barra única `.wb-editor-bar` do `AppComponent` via sinais `input`/`output` (preservando o lazy chunk `@defer` do Blockly).
   * Mantidos apenas os modos `Blocos` e `Código` (removido `Lado a Lado`), reduzindo os chips de inserção no modo Código para os 5 essenciais (`DEFINIR`, `SE ... ENTAO`, `MEDIA()`, `MEDIA_PONDERADA()`, `SE_VAZIO()`).
2. **Painel Direito Unificado (Resultado + Entradas + Passo a Passo):**
   * Removida a aba `Meta` ("Quanto falta para passar?"), o botão manual `Simular`, o texto técnico `simResultMeta` e o bloco estático `Contexto Pedagógico`.
   * Unificados o Dicionário de Entradas e os inputs de simulação ao vivo em uma única lista reativa na aba `Entradas`, mantendo a aba `Passo a Passo` para explicabilidade do cálculo.
3. **Header e Aba Histórico Enxutos:**
   * Substituída a pílula textual de conexão por um botão compacto de ícone no cabeçalho e simplificados os rótulos das abas (`Studio`, `Testes`, `Histórico`, `Guia`).
   * Na aba `Histórico`, mantida apenas a tabela de versões registradas, removendo da UI o comparador `Shadow Run` e os painéis de exportação formal (preservando `GovernanceService`, `validador.js` e endpoints Java intactos).

---

### ADR 033: Saída Categórica (Texto/Status) e Invariante "Texto Apenas em Folha de Retorno"

* **Data:** 02/12/2026
* **Status:** Aprovado

#### Contexto
Até então, toda fórmula do Grade Engine produzia exclusivamente `BigDecimal`. Para representar reprovação por falta ou conversão em conceitos, o autor precisava distorcer a nota numérica (ex.: zerar a média quando `FREQ < 75`), misturando dois fatos distintos do histórico acadêmico: a **nota** apurada e a **situação/conceito** oficial.

#### Decisão
1. **Invariante da v1 — Texto Apenas em Folha de Retorno (`Expr.Texto`):**
   * Adicionado literal textual entre aspas duplas (com escapes `\"` e `\\`) na DSL (`TipoToken.TEXTO`, `Expr.Texto(String)`).
   * Texto é válido exclusivamente como resultado final de um ramo de retorno (`RETORNAR "APROVADO"`). Entradas (`ContextoDeCalculo`), declarações `DEFINIR`, argumentos de funções (exceto ramos do `SE`) e operandos de comparação/aritmética permanecem estritamente numéricos.
   * Essa restrição torna completa e estática a verificação do catálogo opcional `allowedOutputs` em tempo de validação, sem alterar os contratos de entrada.
2. **Inferência Estática de Tipo (`NUMERIC` | `TEXT`) e Contrato Declarado:**
   * O motor infere o tipo da fórmula exclusivamente pela AST (`InferidorDeTipo`), rejeitando mistura de tipos entre ramos do `SE` e qualquer uso de texto em contexto numérico.
   * `FormulaVersion` declara `outputType` (`NUMERIC` padrão para retrocompatibilidade, ou `CATEGORICAL`) e `allowedOutputs` opcional, validados contra a inferência da AST ao salvar e publicar.
3. **Dois Caminhos de Avaliação com Único Motor Aritmético:**
   * `AvaliadorDecimal` permanece o único avaliador aritmético em `BigDecimal`. O caminho categórico (`AvaliadorFormula` → `ValorFormula`) reutiliza `AvaliadorDecimal` para `DEFINIR` e um helper compartilhado (`AvaliadorCondicao`) para condições, avaliando apenas o ramo selecionado e sem aplicar arredondamento sobre texto.
   * Persistência em `FormulaTestCase` e `FormulaExecution` utiliza colunas anuláveis (`expectedText` e `resultText`) com invariante XOR ao lado das colunas numéricas, mantendo API REST aditiva e paridade estrita no `validador.js`.
4. **Bloco Inicial Dedicado no Formula Studio (`ge_formula_root_categorica`):**
   * No editor Blockly, em vez de selecionar o tipo de saída em um `<select>`, o usuário escolhe o bloco inicial (*hat block*) da regra: `Σ Fórmula de Cálculo` (`ge_formula_root`, retorno estritamente numérico) ou `⚑ Fórmula de Situação` (`ge_formula_root_categorica`, retorno sempre categórico/textual com bloco `ge_status` e catálogo opcional).

#### Alternativas Descartadas
* **Texto como valor de primeira classe** (`DEFINIR X = "A"`, comparação texto-a-texto, variáveis textuais): descartada na v1 por exigir `ContextoDeCalculo` polimórfico, sistema de tipos completo e inviabilizar verificação estática simples de `allowedOutputs`.
* **Resultado composto `{ nota, situacao }` em uma única fórmula:** descartada porque acopla o cálculo da nota ao cálculo de situação, dificultando reutilização, auditoria separada e governança independente.
* **Generalização invasiva de `AvaliadorDecimal` e `Funcao` para `ValorFormula`:** descartada por propagar um tipo união por todas as funções numéricas com risco desproporcional ao escopo.

---

### ADR 034: Estrutura de Decisão `CASO ... QUANDO ... ENTAO ... SENAO ... FIM`

* **Data:** 03/12/2026
* **Status:** Aprovado

#### Contexto
Com a introdução de fórmulas categóricas (ADR 033) e tabelas de conversão em menções/conceitos (`"SS"`, `"MS"`, `"MM"`, `"MI"`, `"II"`, `"SR"` ou `"A"`, `"B"`, `"C"`, `"D"`), cadeias extensas de `SE ... ENTAO ... SENAO SE ... FIM` tornam-se verbosas para leitura e auditoria pedagógica.

#### Decisão
1. **Gramática Estruturada `CASO / QUANDO`:**
   * Adicionados os tokens `CASO` e `QUANDO` (e alias `FIM_CASO` para `FIM`) no `Lexer` Java e no `validador.js`.
   * Sintaxe: `CASO (QUANDO <condicao> ENTAO <bloco>)+ SENAO <bloco> FIM?`, exigindo ao menos um ramo `QUANDO`, condição comparativa/lógica válida e ramo padrão `SENAO` obrigatório para preservar totalidade determinística.
2. **Nó Dedicado de AST (`Expr.Caso`):**
   * Em vez de desaçucarar para `SE` aninhados durante o parsing, foi criado o nó `Expr.Caso(List<Quando> ramos, Expr senao)` (e equivalente `{ tipo: 'Caso', ramos, senao }` no `validador.js`).
   * Isso preserva *round-trip* fiel com o bloco visual `ge_caso_quando` no Blockly, mantém mensagens de erro específicas de `CASO`/`QUANDO` e registra passos claros na trilha de auditoria (`PassoDeCalculo`: `"Quando: ..."`).
3. **Semântica, Inferência de Tipo e Curto-Circuito:**
   * `InferidorDeTipo` (e `inferirTipo` em JS) valida que todas as condições `QUANDO` são numéricas/comparativas e que todos os ramos `QUANDO` e `SENAO` produzem o mesmo `TipoValor` (`NUMERIC` ou `TEXT`).
   * `AvaliadorDecimal` e `AvaliadorFormula` avaliam os ramos em ordem com curto-circuito, executando apenas o primeiro ramo verdadeiro ou o `SENAO`.
4. **Bloco Visual `ge_caso_quando` no Formula Studio:**
   * Adicionado o bloco dinâmico `ge_caso_quando` (com botões `+ Quando` / `− Remover quando`), mapeamento bidirecional em `ast-to-blockly.ts` e `dsl-code-generator.ts`, e chip de inserção rápida no editor de código.


---

### ADR 035: Comentário de Linha com `#` (Estilo Python) na DSL

* **Data:** 04/12/2026
* **Status:** Aprovado

#### Contexto
A DSL era usada por coordenação pedagógica (não-dev/não-TI) e já suportava comentários de linha com `//` para documentar portarias/resoluções dentro da fórmula. Para alinhar a escrita a linguagens de script familiares (Python/Ruby/shell) e manter a leitura clara no estilo Portugol, foi solicitada a troca do token de comentário para `#`.

#### Decisão
1. **Lexer (Java e `validador.js`) passa a reconhecer `#` como início de comentário de linha**, ignorando tudo até `\n` (ou fim da entrada). O token `//` deixa de ser tratado como comentário.
2. **Round-trip visual preservado:** `extrairComentarioCabecalho` (`ast-to-blockly.ts`) reconhece linhas iniciadas por `#`, e o gerador DSL (`dsl-code-generator.ts`) emite cabeçalhos com `#`.
3. **Exemplos, seeds e guias atualizados** para usar `#` (Formula Studio, seeds offline, `DemoDataInitializer`, documentação).
4. **Paridade estrita mantida** entre Java e `validador.js`, com testes automatizados atualizados.

#### Consequências
* **Migração necessária:** fórmulas persistidas/compartilhadas que usavam `//` devem ser atualizadas para `#`.
* Comentários ficam consistentes com o objetivo de “facilidade de escrita tipo script + leitura tipo Portugol” para usuários não técnicos.
* A mudança é apenas léxica (não altera AST, avaliação, tipos ou auditoria).

#### Alternativas Consideradas
* **Manter `//` e aceitar `#` como alias:** descartado no momento para evitar duas formas canônicas e ambiguidade de estilo; pode ser reavaliado se houver demanda de compatibilidade.
* **Manter apenas `//`:** descartado por ser menos familiar ao estilo de script solicitado.
