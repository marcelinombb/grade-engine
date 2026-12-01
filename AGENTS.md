# Diretrizes para Agentes de IA (AGENTS.md)

Este documento estabelece as regras, restrições e padrões de engenharia que todo agente de IA deve seguir rigorosamente ao operar neste repositório.

---

## 1. Regra Fundamental: Commits por Fase

> **IMPORTANTE:** Sempre realize um `git commit` imediatamente ao concluir uma fase, tarefa ou refatoração relevante.

* **Critério de Conclusão:** Uma fase só é considerada terminada quando:
  1. O código compila sem erros ou advertências inesperadas (`javac`).
  2. Todos os testes automatizados (Java e JavaScript) passam com 100% de sucesso.
  3. A documentação e as decisões de arquitetura relevantes forem atualizadas.
* **Granularidade:** Não acumule alterações de fases distintas no mesmo commit. Mantenha os commits pequenos, atômicos e descritivos.

---

## 2. Padrão de Mensagens de Commit

Utilize o padrão **Conventional Commits** em português ou inglês:

* `feat:` Adição de novas funcionalidades (ex: suporte a BigDecimal, novas funções).
* `refactor:` Refatoração de código sem alteração de comportamento (ex: extração do pacote de funções).
* `docs:` Criação ou atualização de documentação, ADRs e especificações.
* `test:` Adição ou modificação de casos de teste.
* `fix:` Correção de bugs.
* `chore:` Tarefas de configuração, scripts de build ou tooling.

Exemplos:
* `feat: adicionar suporte a BigDecimal e politica de arredondamento`
* `refactor: extrair definicoes de funcoes para o pacote com.gradeengine.funcoes`
* `docs: registrar ADR 010 sobre catalogo de funcoes`

---

## 3. Registro de Decisões de Arquitetura

* Toda decisão estrutural, de design, nova tecnologia, mudança de contratos de API ou alteração de modelo de dados **deve ser registrada** em `DECISOES_ARQUITETURAIS.md` antes ou juntamente com a entrega da fase.

---

## 4. Paridade Obrigatória com o Validador JavaScript

* O arquivo `validador.js` é a reimplementação da gramática em JavaScript para feedback instantâneo no navegador (Formula Studio / GitHub Pages).
* Qualquer evolução na sintaxe, suporte a novas funções, aliases ou palavras-chave no motor Java **deve manter paridade estrita** com o `validador.js` e ter seus testes validados com `node`.

---

## 5. Integridade do Test Harness (Arcabouço de Testes)

* **Proibição de Adulteração de Testes (Anti-tampering):** O agente **nunca deve afrouxar, desativar, deletar ou mockar artificialmente** testes existentes apenas para fazer uma tarefa passar. Se um teste existente falhar, o código sob teste deve ser corrigido para satisfazer a regra, salvo solicitação explícita do usuário para mudar um requisito de negócio.
* **Harness Único e Canônico:** Simulações de teste e execuções em produção devem usar o mesmo motor determinístico (`Calculation Engine`). Nunca crie um avaliador secundário ou divergente para simulações no Formula Studio.

---

## 6. Princípios Técnicos do Motor de Cálculo

### 6.1. Determinismo Absoluto
* O motor (`grade-engine`) deve ser composto por **funções puras**: sem efeitos colaterais, sem dependência do relógio do sistema e sem chamadas de I/O de rede ou disco durante a avaliação de uma fórmula.
* Entrada idêntica + fórmula idêntica = **exatamente o mesmo resultado**, em qualquer ambiente.

### 6.2. Precisão Decimal e Arredondamento Formal
* O cálculo oficial de notas deve utilizar `BigDecimal` e respeitar a `PoliticaArredondamento` configurada.
* O uso de primitivos `double` só é mantido para retrocompatibilidade com a API legada, nunca para cálculos oficiais de fechamento escolar.

### 6.3. Princípio Aberto/Fechado (OCP) para Funções
* Nenhuma função nova deve ser embutida diretamente como `switch-case` dentro do parser ou dos avaliadores.
* Toda nova função deve ser criada como uma classe independente no pacote `com.gradeengine.engine.functions`, implementando a interface `Funcao` e sendo registrada no `CatalogoDeFuncoes`.
* **Documentação Obrigatória (JavaDoc):** Toda classe de função (`Funcao*`) deve possuir **JavaDoc completo** descrevendo finalidade, sintaxe na DSL, aliases, aridade, comportamento em casos de borda e ao menos um exemplo de uso.

### 6.4. Proteção contra DoS e Expressões Maliciosas
* O motor deve sempre manter proteções ativas contra travamento de thread e estouro de pilha (`PROFUNDIDADE_MAXIMA = 200` para aninhamento de parênteses/árvore).

### 6.5. Preservação de Retrocompatibilidade
* Métodos públicos existentes da `GradeEngine` não devem ser removidos ou alterados de forma a quebrar integrações existentes. Novas capacidades devem ser adicionadas por sobrecarga (*overloading*) ou novos métodos.

### 6.6. Fronteira Ética e Segura da Inteligência Artificial
* A IA atua exclusivamente como assistente (gerando rascunhos de fórmulas DSL, explicando regras e propondo testes).
* **Nenhum cálculo de nota oficial pode delegar a decisão a um modelo de linguagem.** O motor determinístico é o único avaliador de notas.
