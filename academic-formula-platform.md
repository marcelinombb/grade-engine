# Academic Formula Platform
## Visão de produto, arquitetura e roadmap

## 1. Visão geral

A proposta é evoluir o interpretador de fórmulas matemáticas para uma **Academic Formula Platform**.

A diferença entre os dois conceitos é importante:

- **Formula Engine:** recebe uma expressão e devolve um resultado.
- **Academic Formula Platform:** permite criar, validar, versionar, testar, publicar, executar e auditar regras de cálculo acadêmico.

A plataforma deve começar como um sistema determinístico, preparado para incorporar recursos de inteligência artificial posteriormente.

## 2. Visão do produto

A plataforma pode ser organizada em cinco componentes:

| Componente | Responsabilidade |
|---|---|
| Formula Studio | Criação e edição de fórmulas |
| Calculation Engine | Execução determinística das fórmulas |
| Formula Validator | Validação sintática, semântica e testes |
| Formula Registry | Versionamento e publicação |
| AI Assistant | Geração, explicação, recomendações e análise de fórmulas |

O **AI Assistant** pode ser desenvolvido em uma fase posterior. Ele não deve substituir o motor determinístico nem alterar resultados acadêmicos por conta própria.

## 3. Organização do domínio

Cinco conceitos podem formar o núcleo inicial do domínio:

| Conceito | Responsabilidade |
|---|---|
| `Formula` | Identidade e informações gerais da fórmula |
| `FormulaVersion` | Definição imutável de uma versão |
| `FormulaTestCase` | Entradas e resultados esperados para testes |
| `FormulaPublication` | Disponibilização de uma versão para uso |
| `FormulaExecution` | Registro de uma execução e sua referência de versão |

### Versionamento

Uma fórmula publicada não deve ser modificada diretamente. Uma alteração deve gerar uma nova versão.

Exemplo:

| Versão | Descrição | Estado |
|---|---|---|
| 1.0 | Média aritmética das quatro etapas | Histórica |
| 1.1 | Inclusão de recuperação anual | Publicada |
| 1.2 | Alteração em desenvolvimento | Rascunho |

Isso evita que alterações posteriores modifiquem retroativamente cálculos já realizados.

Cada execução deve registrar, no mínimo, a versão exata da fórmula utilizada, as entradas relevantes e o resultado produzido. Também é importante definir como serão tratados o arredondamento, a precisão decimal e eventuais mudanças no catálogo de funções.

## 4. Evolução gradual da DSL

A DSL não precisa começar sofisticada. Uma evolução incremental permite manter o interpretador simples e confiável.

### 4.1. Estrutura declarativa

```text
FORMULA media_anual {

    INPUTS {
        etapa1: DECIMAL
        etapa2: DECIMAL
        etapa3: DECIMAL
        etapa4: DECIMAL
    }

    CALCULATE {
        resultado = MEDIA(
            etapa1,
            etapa2,
            etapa3,
            etapa4
        )
    }

    OUTPUT resultado
}
```

### 4.2. Tipagem

Tipos iniciais possíveis:

```text
DECIMAL
INTEGER
BOOLEAN
```

A linguagem poderá evoluir para tipos opcionais e regras explícitas para valores ausentes, quando houver necessidade.

### 4.3. Funções matemáticas

Um catálogo inicial pode incluir:

```text
MEDIA()
MEDIA_PONDERADA()
MIN()
MAX()
ABS()
ROUND()
```

Cada função deve ter contrato definido: quantidade e tipos de argumentos, comportamento com valores ausentes, precisão e possíveis erros.

### 4.4. Expressões condicionais

```text
SE(condicao, valor1, valor2)
```

### 4.5. Variáveis intermediárias

```text
CALCULATE {
    MEDIA1 = MEDIA(N1, N2)
    MEDIA2 = MEDIA(N3, N4)

    RESULTADO = MEDIA(MEDIA1, MEDIA2)
}
```

**Recomendação técnica:** para cálculos de notas, utilize representação decimal com precisão e escala definidas, em vez de depender de ponto flutuante binário (`float`/`double`). Defina também uma política explícita de arredondamento.

## 5. Arquitetura interna

Uma organização pragmática, sem excesso de abstrações, poderia ser:

```text
academic-formula-platform/
│
├── formula/
│   ├── domain/
│   │   ├── Formula
│   │   ├── FormulaVersion
│   │   └── FormulaTestCase
│   │
│   ├── application/
│   │   ├── CreateFormula
│   │   ├── ValidateFormula
│   │   ├── TestFormula
│   │   ├── PublishFormula
│   │   └── ExecuteFormula
│   │
│   └── infrastructure/
│       └── persistence/
│
├── engine/
│   ├── lexer/
│   ├── parser/
│   ├── ast/
│   ├── validator/
│   ├── interpreter/
│   └── functions/
│
└── api/
```

A separação conceitual é:

- `formula`: gerencia o ciclo de vida das fórmulas.
- `engine`: interpreta e executa a linguagem.
- `api`: expõe as funcionalidades.

O Engine não precisa conhecer conceitos como aluno, turma, disciplina ou período letivo. Ele recebe entradas tipadas e produz um resultado segundo uma definição de fórmula.

Essa independência facilita reutilizá-lo em outros domínios.

## 6. Experiência de utilização

Um Formula Studio poderia oferecer o seguinte fluxo:

1. Criar uma fórmula.
2. Definir suas variáveis de entrada.
3. Escrever ou editar a expressão.
4. Validar sintaxe e semântica.
5. Criar casos de teste.
6. Simular cálculos.
7. Publicar uma versão.

O simulador deve executar a mesma implementação do motor utilizado em produção. Assim, a simulação não se torna uma segunda implementação potencialmente divergente.

## 7. Onde entra a inteligência artificial?

Um módulo separado, chamado `Formula Assistant`, poderia oferecer:

| Funcionalidade | Exemplo |
|---|---|
| Natural Language to DSL | Descrever uma regra e gerar uma expressão DSL |
| Formula Explanation | Explicar uma fórmula em linguagem acessível |
| Formula Comparison | Explicar diferenças entre versões |
| Test Generation | Sugerir cenários de teste |

### Exemplo: explicar uma fórmula

Entrada:

```text
SE(
    MEDIA(N1, N2) >= 7,
    MEDIA(N1, N2),
    MEDIA(N1, N2, REC)
)
```

Explicação possível:

> A fórmula calcula inicialmente a média das duas avaliações. Caso o resultado seja igual ou superior a 7, mantém essa média. Caso contrário, considera também a nota de recuperação no cálculo.

### Fluxo seguro para geração de fórmulas

1. O usuário descreve a regra em linguagem natural.
2. O LLM propõe uma expressão DSL.
3. O parser e o validador verificam a expressão.
4. O sistema apresenta a fórmula e os testes sugeridos.
5. Uma pessoa responsável revisa e aprova.
6. A versão aprovada pode ser publicada.

A IA não deve publicar fórmulas automaticamente nem decidir aprovação ou reprovação de alunos.

## 8. Roadmap recomendado

### Fase 1 — Formula Engine

- [ ] Lexer e Parser
- [ ] AST
- [ ] Validação semântica
- [ ] Interpretador
- [ ] Funções matemáticas
- [ ] Tratamento explícito de erros e valores ausentes
- [ ] Precisão decimal e arredondamento definidos
- [ ] Testes automatizados

### Fase 2 — Academic Formula Platform

- [ ] Cadastro de fórmulas
- [ ] Versionamento imutável
- [ ] Catálogo de funções
- [ ] Casos de teste persistidos
- [ ] Simulador
- [ ] Publicação e auditoria
- [ ] Histórico de execuções

### Fase 3 — Intelligent Formula Platform

- [ ] Geração de DSL com LLM
- [ ] Explicação de fórmulas
- [ ] Geração assistida de testes
- [ ] Comparação inteligente entre versões
- [ ] Análise de padrões acadêmicos, se houver dados adequados

## 9. Decisão arquitetural: quem é o proprietário da fórmula?

Há três modelos possíveis:

### Modelo 1 — Instituição

Cada instituição cria e mantém suas próprias fórmulas.

**Vantagem:** autonomia total.

**Desvantagem:** repetição de configurações semelhantes entre instituições.

### Modelo 2 — Sistema

O ERP oferece fórmulas oficiais, administradas centralmente.

**Vantagem:** padronização e governança central.

**Desvantagem:** menor flexibilidade para diferenças pedagógicas.

### Modelo 3 — Híbrido

O sistema oferece modelos de fórmulas reutilizáveis, mas cada instituição pode copiá-los, personalizá-los e manter suas próprias versões.

**Vantagem:** combina reutilização com autonomia institucional.

**Recomendação:** começar pelo modelo híbrido. Um catálogo central pode disponibilizar modelos; a instituição cria uma cópia independente para personalização. A relação com o modelo de origem pode ser preservada para rastreabilidade, sem fazer alterações no modelo central modificarem fórmulas institucionais já copiadas ou publicadas.

Essa decisão influencia o versionamento, a publicação e o isolamento multi-tenant.

## 10. Considerações de governança e segurança

Como a plataforma pode lidar com dados acadêmicos de crianças e adolescentes:

- Defina finalidade e base legal para cada uso de dados.
- Minimize os dados enviados a serviços de IA.
- Evite usar dados identificáveis de alunos para treinamento sem uma avaliação jurídica e de privacidade adequada.
- Controle quem pode criar, aprovar, publicar e executar fórmulas.
- Registre alterações, publicações e execuções.
- Não utilize previsões de modelos como decisão automática de aprovação, reprovação ou outras decisões acadêmicas relevantes.
- Mantenha o cálculo oficial determinístico, reproduzível e auditável.

## 11. Síntese da proposta

A evolução recomendada é:

```text
Formula Engine
      |
      v
Academic Formula Platform
      |
      v
Intelligent Formula Platform
```

O motor de fórmulas é o núcleo técnico. A plataforma acrescenta ciclo de vida, governança, testes, publicação e auditoria. A camada inteligente oferece assistência, sem assumir a autoridade sobre as regras ou os resultados acadêmicos.

**Princípio arquitetural central:** a IA pode ajudar a criar e compreender regras; o motor determinístico é quem as valida e executa.
