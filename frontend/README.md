# Frontend — Formula Studio (Angular 20 Signals First)

Interface web interativa para modelagem, validação, simulação e governança de fórmulas acadêmicas, construída com **Angular 20** usando arquitetura **Signals First** (`signal()`, `computed()` e controle de fluxo nativo `@if`/`@for`).

> **Demo Online:** [marcelinombb.github.io/grade-engine](https://marcelinombb.github.io/grade-engine/)

---

## Funcionalidades

- **Regras, Expressão & Simulador (Tela Unificada):**
  - Dicionário de Entradas (*Schema*) com criação/remoção imutável e detecção automática de variáveis não mapeadas.
  - Editor DSL com atalhos de funções e validação léxica/sintática instantânea.
  - Simulador interativo em tempo real integrado abaixo do editor, reagindo a cada alteração de fórmula, nota ou política de arredondamento.
- **Harness de Testes & Qualidade:** cadastro de cenários esperados, execução da bateria completa e **Quality Gate** visual para liberação de publicação.
- **Histórico & Auditoria:** visualização de versões e especificação formal da fórmula.
- **Guia de Fórmulas & Funções:** referência completa de operadores, catálogo de funções e receitas prontas com botão de carregamento direto no editor.

---

## Modo Híbrido (Spring Boot API + Standalone Client-Side)

O Formula Studio adapta-se automaticamente ao ambiente:

1. **Conectado ao Backend Spring Boot:** todas as simulações, testes e publicações rodam no motor oficial Java (`BigDecimal`).
2. **Modo Standalone (GitHub Pages / Offline):** quando não há backend acessível, utiliza o avaliador determinístico em [`validador.js`](../validador.js) diretamente no navegador e persiste fórmulas, versões e testes no `localStorage`.
3. **URL Configurável:** clique na pílula de status no cabeçalho para conectar a qualquer URL de backend (ex: `http://localhost:8080` ou uma instância em nuvem como Render/Fly.io) ou restaurar os dados de demonstração.

---

## Executando Localmente

**Pré-requisitos:** Node.js 20+.

```bash
cd frontend

# Instalar dependências
npm install

# Servidor de desenvolvimento (http://localhost:4200)
npm start

# Build de produção padrão (dist/frontend)
npm run build

# Build para GitHub Pages (gera bundle diretamente em ../docs)
npm run build:gh-pages
```

---

## Estrutura de Arquivos

```text
frontend/
├── public/
│   └── validador.js              # Cópia sincronizada do validador/avaliador client-side
├── src/
│   ├── index.html                # Carrega fontes e validador.js
│   ├── styles.css                # Tokens do Design System escuro
│   └── app/
│       ├── app.component.ts      # Estado reativo 100% Signals First + persistência offline
│       ├── app.component.html    # Template moderno (@if, @for)
│       ├── app.component.css     # Estilos do Formula Studio
│       └── services/
│           └── formula.service.ts # Cliente HTTP tipado com URL de API configurável
├── angular.json                  # Configurações production, development e gh-pages
└── package.json
```

---

## Deploy no GitHub Pages

O workflow [`.github/workflows/pages.yml`](../.github/workflows/pages.yml) automatiza o build (`npm run build:gh-pages`) e publica a pasta `docs/` sempre que há push na branch `main` alterando `frontend/**`, `validador.js` ou `docs/**`.
