# Diretrizes para Agentes de IA (AGENTS.md)

Este documento estabelece as regras e padrões de trabalho que todo agente de IA deve seguir ao operar neste repositório.

---

## 1. Regra Fundamental: Commits por Fase

> **IMPORTANTE:** Sempre realize um `git commit` imediatamente ao concluir uma fase, tarefa ou refatoração relevante.

* **Critério de Conclusão:** Uma fase só é considerada terminada quando:
  1. O código compila sem erros ou advertências inesperadas.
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

## 4. Paridade com o Validador JavaScript

* O arquivo `validador.js` é a reimplementação da gramática em JavaScript para feedback instantâneo no navegador (Formula Studio / GitHub Pages).
* Qualquer evolução na sintaxe, suporte a novas funções ou palavras-chave no motor Java **deve manter paridade** com o `validador.js` e ter seus testes validados com `node`.
