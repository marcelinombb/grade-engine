# Roadmap de Melhorias — Grade Engine / Formula Studio

Este roadmap organiza melhorias para tornar a DSL e o Formula Studio **mais fáceis de escrever e ler por coordenação pedagógica (não-dev / não-TI)**, sem abrir mão do determinismo, da auditoria e da paridade Java/JS.

## Princípios (inegociáveis)

- **Determinismo absoluto:** mesma entrada + mesma fórmula = mesmo resultado (sem I/O/relógio/IA no cálculo). Ver `AGENTS.md`.
- **Público-alvo não técnico:** sintaxe que lê como regra/norma; evitar símbolos crípticos e “mágica”.
- **Portugol como forma canônica de leitura:** `DEFINIR`, `SE/ENTAO/SENAO/FIM`, `CASO/QUANDO`, `RETORNAR`, `E/OU/NAO`.
- **Açúcar de script só quando for inequívoco:** inspirado em Python/Lua/Ruby, mas sem semântica implícita perigosa.
- **Paridade estrita Java ↔ JS:** qualquer mudança de gramática/função/alias no motor Java deve espelhar no `validador.js` e passar nos testes (`node --test validador.test.js` + testes Java). Ver `AGENTS.md` §4.
- **OCP para funções:** função nova = classe em `com.gradeengine.engine.functions` implementando `Funcao`, registrada no `CatalogoDeFuncoes`, com JavaDoc completo (finalidade, sintaxe, aliases, aridade, bordas, exemplo). Ver `AGENTS.md` §6.3.
- **Sem afrouxar testes:** corrigir o código, não o teste (salvo mudança explícita de requisito). Ver `AGENTS.md` §5.
- **Decisão arquitetural registrada:** mudanças de linguagem/contrato exigem ADR em `DECISOES_ARQUITETURAIS.md`.

## Status

- [x] Concluído
- [ ] Planejado

---

## Fase 0 — Concluído (base recente)

- [x] Literais numéricos, aritmética, comparações, `SE` funcional, funções base (`MEDIA`, `SOMA`, `MIN/MAX/MAIOR/MENOR`, `ARRED`, `SE_VAZIO`, `LIMITAR/CLAMP`, `MEDIA_MAIORES`).
- [x] Portugol legível: `DEFINIR`, `SE ... ENTAO ... SENAO ... FIM`, `SENAO SE`, `RETORNAR` opcional, escopo local de `DEFINIR`.
- [x] Facilidades: porcentagem literal (`30%`), `NAO/NÃO/NOT`, `MEDIA_PONDERADA`.
- [x] Saída categórica (`NUMERIC`/`CATEGORICAL`), literais textuais em retorno, `allowedOutputs`, auditoria.
- [x] Estrutura `CASO ... QUANDO ... ENTAO ... SENAO ... FIM`.
- [x] Formula Studio híbrido (Blockly + Código DSL), round-trip AST, simulação/passo a passo, Test Harness, publicação com quality gate.
- [x] **Comentário de linha com `#` (estilo Python).** *Migração:* fórmulas que usavam `//` devem trocar para `#`.

---

## Fase 1 — Curto prazo (alto valor, baixo risco)

Foco: reduzir atrito de escrita sem mudar a semântica do motor.

### 1.1 Funções de domínio (OCP + paridade)
- [ ] **`ENTRE(valor, min, max)`** — retorna verdadeiro quando `min <= valor <= max` (inclusivo).
  - Motivação: faixas de nota/conceito sem repetir variável (`4 <= media E media < 7`).
  - Critério: Java + `validador.js` + JavaDoc + testes de borda (limites inclusivos, min>max = erro claro) + bloco/guia no Studio.
- [ ] **`ESTA_VAZIO(x)`** (predicado booleano) — verdadeiro quando a variável não foi informada/está ausente.
  - Motivação: distinguir “não lançou exame” de “tirou 0” (caso real de `MEDIA_FINAL`/`EXAME`). Complementa `SE_VAZIO` (que é coalescência numérica).
  - Critério: sem confundir ausência com `0`; documentar diferença vs `SE_VAZIO`; paridade JS; testes.

### 1.2 Aliases léxicos simples (lexer, sem ambiguidade)
- [ ] **`<>` como alias de diferente** (além de `!`).
  - Motivação: familiar a Excel/Portugol; leitura natural para não-dev.
- [ ] **`==` como alias de igualdade** (além de `=`).
  - Motivação: familiar a quem já viu script; manter `=` como forma canônica na documentação.
  - Regra: não introduzir `===`, `!=` com semântica diferente, nem atribuição implícita.
- [ ] Revisar mensagens de erro para linguagem “pedagógica” (ex.: “faltou fechar o SE com FIM”, “a função X precisa de N argumentos…”), mantendo equivalência de significado e cobrindo casos comuns.

### 1.3 Documentação e UX de escrita
- [ ] Atualizar Guia/receitas do Studio para preferir `#` e mostrar `ENTRE`/`ESTA_VAZIO` quando implementados.
- [ ] Adicionar “cola rápida” no editor (1 tela) com as 10 construções mais usadas.
- [ ] ADR para cada mudança de sintaxe/semântica de linguagem.

---

## Fase 2 — Médio prazo (valor alto, exige mudança de gramática)

Requer alteração coordenada em lexer/parser/AST/avaliador/inferidor (Java + JS) e round-trip do Blockly.

- [ ] **Comparação encadeada** (estilo matemática/Python): `4 <= media < 7`, `0 <= nota <= 10`.
  - Semântica: equivalente a conjunção (`4 <= media E media < 7`) com avaliação única de cada termo intermediário.
  - Critério: paridade Java/JS; AST/trilha de passo a passo claras; testes de precedência/curto-circuito; Blockly consegue representar ou faz fallback seguro.
- [ ] **`SENAOSE` (palavra única) como alias** de `SENAO SE` (tolerância de digitação/variante).
- [ ] **Operador `^` ou função `POTENCIA(base, exp)`** apenas se houver demanda real (evitar feature sem caso de uso).
- [ ] **Constantes nomeadas legíveis** opcionais (`PI` já existe? verificar; `NOTA_MAXIMA` como convenção documental, não mágica).
- [ ] Melhorar **diagnósticos**: posição/trecho do erro (linha/coluna) no parser Java e no `validador.js`, para feedback útil no editor.

---

## Fase 3 — Médio/longo prazo (evolução de produto)

- [ ] **Catálogo de funções “de negócio”** (via OCP), avaliadas por demanda real:
  - `ARRED_PARA_CIMA` / `ARRED_PARA_BAIXO` (além de modo por política) — só se necessário.
  - `MAIOR_ENTRE(a,b)` / `MENOR_ENTRE(a,b)` já cobertos por aliases? consolidar nomenclatura.
  - Funções de conceito/menção (mapeamento) — avaliar se `CASO/QUANDO` já resolve (preferir não duplicar).
- [ ] **Validação semântica amigável no Studio**: avisar “variável do schema não usada / usada mas não declarada” (já existe base), com texto pedagógico.
- [ ] **Biblioteca de receitas versionadas** (templates oficiais) alinhada às normas comuns (LDB, frequência 75%, exame, recuperação paralela, menções) — sem hardcode de regra institucional no motor.
- [ ] **Importação/exportação de “pacote de regra”** (fórmula + schema + testes + política) para reuso entre instituições.
- [ ] **Acessibilidade e i18n do editor** (textos, teclado, leitor de tela) — importante para adoção ampla.
- [ ] **Observabilidade de execução** (já há auditoria) — relatórios de divergência Shadow Run mais claros para não-TI.

---

## Exploratória (somente com evidência de necessidade)

- [ ] Blocos/DSL para **regras por faixa configurável** sem codificação complexa (pode conflitar com `CASO/QUANDO`; avaliar).
- [ ] Suporte a **mais tipos de entrada** além de decimal (ex.: inteiro/booleano explícito no schema) — avaliar impacto no motor e na UX.
- [ ] “Modo leitura em linguagem natural” gerado a partir da AST (texto explicativo) — determinístico, derivado da AST (não IA).

---

## O que NÃO fazer (guarda-corpos)

- [ ] Não tornar a linguagem Turing-completa (sem loops livres, recursão do usuário, macros).
- [ ] Não usar indentação com significado (estilo Python) — frágil para editor web/Blockly e para não-dev.
- [ ] Não adicionar `truthy/falsy` implícito, coerção texto↔número, ou efeitos colaterais.
- [ ] Não criar avaliador paralelo fora do motor determinístico (nem no frontend para “simular diferente”).
- [ ] Não delegar cálculo oficial a IA.
- [ ] Não multiplicar sinônimos sem necessidade (1 forma canônica + poucos aliases).

---

## Definição de pronto (para cada item do roadmap)

1. Implementação Java + paridade em `validador.js`.
2. Testes automatizados passando (Java + `node --test validador.test.js`) e, quando afetar UI, testes do frontend.
3. JavaDoc completo para funções novas (com exemplo).
4. Guia/receitas/Blockly atualizados quando a feature for exposta ao usuário.
5. ADR em `DECISOES_ARQUITETURAIS.md` para mudança de linguagem/contrato/comportamento.
6. Commit atômico por fase, mensagem convencional (`feat`/`refactor`/`docs`/`test`/`fix`/`chore`).

---

## Ordem recomendada de execução

1. **Fase 1.1 + 1.2** (`ENTRE`, `ESTA_VAZIO`, `<>`, `==`, mensagens) — maior ganho de usabilidade com menor risco.
2. **Fase 2 (comparação encadeada)** — ganho forte de legibilidade, mas mexe na gramática (planejar ADR + testes de borda antes).
3. **Fase 3** conforme demanda real de instituições/usuários.
