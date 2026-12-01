import { Component, OnInit, inject, signal, computed } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import {
  FormulaService,
  Formula,
  FormulaVersion,
  DefinicaoInput,
  FormulaTestCase,
  RelatorioTestes,
  RoundingPolicy,
  PassoDeCalculo,
  ResultadoMeta
} from './services/formula.service';

declare global {
  interface Window {
    validarFormula?: (formula: string) => {
      valida: boolean;
      descricao?: string;
      erro?: string;
      variaveis?: string[];
    };
    avaliarFormula?: (
      formula: string,
      inputs: Record<string, number>,
      roundingPolicy?: { precision?: number; mode?: string }
    ) => {
      ok: boolean;
      resultado?: number;
      passos?: PassoDeCalculo[];
      erro?: string;
    };
    calcularNotaNecessaria?: (
      formula: string,
      inputs: Record<string, number>,
      targetVar: string,
      targetGrade: number,
      minVal?: number,
      maxVal?: number,
      roundingPolicy?: { precision?: number; mode?: string }
    ) => ResultadoMeta;
  }
}

interface OfflineStore {
  formulas: Formula[];
  versions: Record<string, FormulaVersion[]>;
  tests: Record<string, FormulaTestCase[]>;
}

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './app.component.html',
  styleUrls: ['./app.component.css']
})
export class AppComponent implements OnInit {
  private formulaService = inject(FormulaService);

  // ==========================================
  // SIGNALS STATE (Angular 20 Signals First)
  // ==========================================

  // Conectividade com API
  readonly apiOnline = signal<boolean>(false);
  readonly modalConfigApi = signal<boolean>(false);
  readonly apiUrlInput = signal<string>('');
  readonly apiCheckLoading = signal<boolean>(false);

  private readonly OFFLINE_STORAGE_KEY = 'grade_engine_studio_data_v1';
  private offlineStore: OfflineStore | null = null;

  // Fórmulas
  readonly formulas = signal<Formula[]>([]);
  readonly selectedFormulaCode = signal<string>('');

  // Versões
  readonly versions = signal<FormulaVersion[]>([]);
  readonly selectedVersionNumber = signal<string>('');

  // Editor DSL e Arredondamento
  readonly expression = signal<string>('');
  readonly roundPrecision = signal<number>(1);
  readonly roundMode = signal<string>('HALF_UP');

  // Test Harness
  readonly testCases = signal<FormulaTestCase[]>([]);
  readonly testReport = signal<RelatorioTestes | null>(null);

  // Simulador & Explicabilidade (Memorial de Cálculo + Meta)
  readonly simInputs = signal<Record<string, number>>({});
  readonly simResult = signal<number | null>(null);
  readonly simResultMeta = signal<string>('Aguardando simulação');
  readonly simSteps = signal<PassoDeCalculo[]>([]);
  readonly targetVariable = signal<string>('');
  readonly targetGrade = signal<number>(6.0);
  readonly targetResult = signal<ResultadoMeta | null>(null);

  // Navegação
  readonly activeTab = signal<'studio' | 'testes' | 'simulador' | 'historico' | 'guia'>('studio');

  // Modais (Signals)
  readonly modalNovaFormula = signal<boolean>(false);
  readonly novoFormulaCode = signal<string>('');
  readonly novoFormulaName = signal<string>('');
  readonly novoFormulaCat = signal<string>('EDUCACAO_BASICA');
  readonly novoFormulaDesc = signal<string>('');

  readonly modalNovaVersao = signal<boolean>(false);
  readonly novoVersaoNum = signal<string>('');

  readonly modalNovoInput = signal<boolean>(false);
  readonly novoInputNome = signal<string>('');
  readonly novoInputMin = signal<number>(0.0);
  readonly novoInputMax = signal<number>(10.0);
  readonly novoInputReq = signal<boolean>(true);
  readonly novoInputDesc = signal<string>('');

  readonly modalNovoTeste = signal<boolean>(false);
  readonly novoTesteDesc = signal<string>('');
  readonly novoTesteInputs = signal<Record<string, number>>({});
  readonly novoTesteExp = signal<number>(7.5);

  // ==========================================
  // COMPUTED SIGNALS (Reatividade Derivada)
  // ==========================================

  readonly currentFormula = computed<Formula | null>(() => {
    const list = this.formulas();
    const code = this.selectedFormulaCode();
    return list.find(f => f.code === code) || (list.length > 0 ? list[0] : null);
  });

  readonly currentVersion = computed<FormulaVersion | null>(() => {
    const list = this.versions();
    const num = this.selectedVersionNumber();
    return list.find(v => v.version === num) || (list.length > 0 ? list[0] : null);
  });

  readonly schemaKeys = computed<string[]>(() => {
    const v = this.currentVersion();
    return v?.inputsSchema ? Object.keys(v.inputsSchema) : [];
  });

  readonly validationResult = computed(() => {
    const expr = (this.expression() || '').trim();
    if (!expr) {
      return { valida: true, descricao: 'Digite uma fórmula para validar.', variaveis: [] };
    }
    const validador = window.validarFormula;
    if (typeof validador === 'function') {
      return validador(expr);
    }
    return { valida: true, descricao: 'Validador carregando...', variaveis: [] };
  });

  readonly syntaxValid = computed(() => this.validationResult().valida);
  readonly syntaxDesc = computed(() => this.validationResult().descricao || '');
  readonly syntaxError = computed(() => this.validationResult().erro || '');

  readonly unmappedVariables = computed<string[]>(() => {
    const res = this.validationResult();
    if (!res.valida || !res.variaveis) return [];
    const schema = this.currentVersion()?.inputsSchema || {};
    const schemaKeysSet = new Set(Object.keys(schema).map(k => k.toUpperCase()));
    return res.variaveis.filter(v => !schemaKeysSet.has(v.toUpperCase()));
  });

  readonly contractValid = computed(() => this.unmappedVariables().length === 0);

  readonly contractMessage = computed(() => {
    const unmapped = this.unmappedVariables();
    if (unmapped.length > 0) {
      const lista = unmapped.join(', ');
      return `Contrato incompleto: ${unmapped.length} variável(is) sem definição no schema (${lista}).`;
    }
    return 'Contrato válido: todas as variáveis estão declaradas no schema de entradas.';
  });

  readonly historyDslSpec = computed(() => {
    const v = this.currentVersion();
    if (!v) return 'Nenhuma versão selecionada.';

    const inputsLines = Object.entries(v.inputsSchema || {}).map(([k, d]) => {
      const nome = d.nome || d.name || k;
      const tipo = d.tipo || d.type || 'DECIMAL';
      const min = d.min !== undefined ? d.min : 0;
      const max = d.max !== undefined ? d.max : 10;
      const req = d.obrigatorio !== undefined ? d.obrigatorio : (d.required !== undefined ? d.required : true);
      const desc = d.descricao || d.description || '';
      return `    ${nome}: ${tipo} [min=${min}, max=${max}, required=${req}] // ${desc}`;
    }).join('\n');

    return `
// AUDITORIA E ESPECIFICAÇÃO FORMAL DA VERSÃO ${v.version}
Fórmula: ${v.formulaCode}
Status: ${v.status}
Criada em: ${v.createdAt || 'N/A'}
Publicada em: ${v.publishedAt || 'Não publicada'}
Publicada por: ${v.publishedBy || 'N/A'}

FORMULA ${v.formulaCode} {
  INPUTS {
${inputsLines}
  }

  POLICY {
    precision: ${v.roundingPolicy?.precision || 1}
    mode: ${v.roundingPolicy?.mode || 'HALF_UP'}
  }

  CALCULATE {
    resultado = ${v.expression}
  }

  OUTPUT resultado
}
    `.trim();
  });

  // ==========================================
  // INICIALIZAÇÃO E PERSISTÊNCIA OFFLINE
  // ==========================================

  ngOnInit(): void {
    this.apiUrlInput.set(this.formulaService.apiUrl);
    this.verificarConexaoECarregar();
  }

  verificarConexaoECarregar(): void {
    this.apiCheckLoading.set(true);
    this.formulaService.checkConnection().subscribe(online => {
      this.apiOnline.set(online);
      this.apiCheckLoading.set(false);
      this.carregarFormulas();
    });
  }

  abrirModalConfigApi(): void {
    this.apiUrlInput.set(this.formulaService.apiUrl);
    this.modalConfigApi.set(true);
  }

  salvarConfigApi(): void {
    const normalized = this.formulaService.setApiUrl(this.apiUrlInput());
    this.apiUrlInput.set(normalized);
    this.modalConfigApi.set(false);
    this.verificarConexaoECarregar();
  }

  usarModoOffline(): void {
    this.formulaService.setApiUrl('');
    this.apiUrlInput.set('');
    this.apiOnline.set(false);
    this.modalConfigApi.set(false);
    this.carregarFormulas();
  }

  resetarDadosDemoOffline(): void {
    if (!confirm('Restaurar todas as fórmulas, versões e testes de demonstração locais?')) return;
    try {
      localStorage.removeItem(this.OFFLINE_STORAGE_KEY);
    } catch {
      // ignore
    }
    this.offlineStore = this.criarStoreDemoInicial();
    this.persistirOfflineStore();
    this.modalConfigApi.set(false);
    if (!this.apiOnline()) {
      this.carregarMockFallback();
    }
  }

  private getOfflineStore(): OfflineStore {
    if (this.offlineStore) return this.offlineStore;
    try {
      const raw = localStorage.getItem(this.OFFLINE_STORAGE_KEY);
      if (raw) {
        const parsed = JSON.parse(raw) as OfflineStore;
        if (parsed && Array.isArray(parsed.formulas) && parsed.formulas.length > 0) {
          this.offlineStore = parsed;
          return parsed;
        }
      }
    } catch {
      // ignore corrupted storage
    }
    this.offlineStore = this.criarStoreDemoInicial();
    this.persistirOfflineStore();
    return this.offlineStore;
  }

  private persistirOfflineStore(): void {
    if (!this.offlineStore) return;
    try {
      localStorage.setItem(this.OFFLINE_STORAGE_KEY, JSON.stringify(this.offlineStore));
    } catch {
      // ignore storage quota errors
    }
  }

  private criarStoreDemoInicial(): OfflineStore {
    const now = new Date().toISOString();
    return {
      formulas: [
        {
          code: 'MEDIA_ANUAL',
          name: 'Média Anual com Recuperação',
          description: 'Calcula a média de duas etapas regulares (N1 e N2). Se menor que 6.0, calcula a média entre a média regular e a prova de recuperação (REC).',
          category: 'EDUCACAO_BASICA'
        },
        {
          code: 'MEDIA_PONDERADA_GRADUACAO',
          name: 'Média Ponderada da Graduação (P1x2 + P2x3 + Trabx1)',
          description: 'Ponderação clássica de graduação: P1 tem peso 2, P2 tem peso 3 e Trabalhos tem peso 1.',
          category: 'ENSINO_SUPERIOR'
        }
      ],
      versions: {
        MEDIA_ANUAL: [
          {
            id: 'demo_v1_media_anual',
            formulaCode: 'MEDIA_ANUAL',
            version: '1.0',
            expression: 'SE(MEDIA(N1, N2) >= 6, MEDIA(N1, N2), MEDIA(MEDIA(N1, N2), COALESCE(REC, 0)))',
            inputsSchema: {
              N1: { nome: 'N1', tipo: 'DECIMAL', min: 0, max: 10, obrigatorio: true, descricao: 'Nota do 1º Semestre' },
              N2: { nome: 'N2', tipo: 'DECIMAL', min: 0, max: 10, obrigatorio: true, descricao: 'Nota do 2º Semestre' },
              REC: { nome: 'REC', tipo: 'DECIMAL', min: 0, max: 10, obrigatorio: false, descricao: 'Prova de Recuperação Semestral' }
            },
            roundingPolicy: { precision: 1, mode: 'HALF_UP' },
            status: 'DRAFT',
            createdAt: now
          }
        ],
        MEDIA_PONDERADA_GRADUACAO: [
          {
            id: 'demo_v1_media_ponderada',
            formulaCode: 'MEDIA_PONDERADA_GRADUACAO',
            version: '1.0',
            expression: 'ARRED((P1 * 2 + P2 * 3 + TRAB * 1) / 6, 2)',
            inputsSchema: {
              P1: { nome: 'P1', tipo: 'DECIMAL', min: 0, max: 10, obrigatorio: true, descricao: 'Prova 1 (Peso 2)' },
              P2: { nome: 'P2', tipo: 'DECIMAL', min: 0, max: 10, obrigatorio: true, descricao: 'Prova 2 (Peso 3)' },
              TRAB: { nome: 'TRAB', tipo: 'DECIMAL', min: 0, max: 10, obrigatorio: true, descricao: 'Trabalhos Práticos (Peso 1)' }
            },
            roundingPolicy: { precision: 2, mode: 'HALF_UP' },
            status: 'DRAFT',
            createdAt: now
          }
        ]
      },
      tests: {
        'MEDIA_ANUAL::1.0': [
          { id: 't1', description: 'Aprovado direto sem necessidade de recuperação', inputs: { N1: 7.0, N2: 8.0 }, expectedOutput: 7.5 },
          { id: 't2', description: 'Recuperação aplicada com sucesso', inputs: { N1: 4.0, N2: 4.0, REC: 8.0 }, expectedOutput: 6.0 },
          { id: 't3', description: 'Recuperação insuficiente para aprovação', inputs: { N1: 2.0, N2: 4.0, REC: 4.0 }, expectedOutput: 3.5 }
        ],
        'MEDIA_PONDERADA_GRADUACAO::1.0': [
          { id: 't4', description: 'Cálculo ponderado regular', inputs: { P1: 7.5, P2: 8.2, TRAB: 9.0 }, expectedOutput: 8.1 },
          { id: 't5', description: 'Nota máxima em todas as etapas', inputs: { P1: 10.0, P2: 10.0, TRAB: 10.0 }, expectedOutput: 10.0 }
        ]
      }
    };
  }

  carregarFormulas(): void {
    if (this.apiOnline()) {
      this.formulaService.getFormulas().subscribe({
        next: (data) => {
          this.formulas.set(data);
          if (data.length > 0) {
            this.selecionarFormula(data[0].code);
          } else {
            this.carregarMockFallback();
          }
        },
        error: () => this.carregarMockFallback()
      });
    } else {
      this.carregarMockFallback();
    }
  }

  private carregarMockFallback(): void {
    const store = this.getOfflineStore();
    this.formulas.set([...store.formulas]);
    if (store.formulas.length > 0) {
      this.selecionarFormula(store.formulas[0].code);
    }
  }

  selecionarFormula(code: string): void {
    this.selectedFormulaCode.set(code);
    this.carregarVersoes(code);
  }

  carregarVersoes(code: string): void {
    if (this.apiOnline()) {
      this.formulaService.getVersions(code).subscribe({
        next: (data) => {
          this.versions.set(data);
          if (data.length > 0) {
            this.selecionarVersaoObj(data[0]);
          } else {
            this.carregarVersaoMock(code);
          }
        },
        error: () => this.carregarVersaoMock(code)
      });
    } else {
      this.carregarVersaoMock(code);
    }
  }

  private carregarVersaoMock(code: string): void {
    const store = this.getOfflineStore();
    if (!store.versions[code] || store.versions[code].length === 0) {
      store.versions[code] = [
        {
          id: 'v1_' + Date.now(),
          formulaCode: code,
          version: '1.0',
          expression: 'MEDIA(N1, N2)',
          inputsSchema: {
            N1: { nome: 'N1', tipo: 'DECIMAL', min: 0, max: 10, obrigatorio: true, descricao: 'Nota 1' },
            N2: { nome: 'N2', tipo: 'DECIMAL', min: 0, max: 10, obrigatorio: true, descricao: 'Nota 2' }
          },
          roundingPolicy: { precision: 1, mode: 'HALF_UP' },
          status: 'DRAFT',
          createdAt: new Date().toISOString()
        }
      ];
      this.persistirOfflineStore();
    }
    const list = store.versions[code];
    this.versions.set([...list]);
    this.selecionarVersaoObj(list[0]);
  }

  selecionarVersaoObj(v: FormulaVersion): void {
    this.selectedVersionNumber.set(v.version);
    this.expression.set(v.expression || '');
    this.roundPrecision.set(v.roundingPolicy?.precision ?? 1);
    this.roundMode.set(v.roundingPolicy?.mode || 'HALF_UP');
    this.testReport.set(null);

    const inputs: Record<string, number> = {};
    const schema = v.inputsSchema || {};
    const keys = Object.keys(schema);
    for (const k of keys) {
      inputs[k] = 7.0;
    }
    this.simInputs.set(inputs);
    this.simResult.set(null);
    this.simSteps.set([]);
    this.simResultMeta.set('Aguardando simulação');
    this.targetVariable.set(keys.length > 0 ? keys[keys.length - 1] : '');
    this.targetResult.set(null);

    this.carregarTestes();
    if (keys.length > 0) {
      this.simularCalculo();
    }
  }

  selecionarVersao(versionNumber: string): void {
    this.selectedVersionNumber.set(versionNumber);
    const v = this.versions().find(item => item.version === versionNumber);
    if (v) {
      this.selecionarVersaoObj(v);
    }
  }

  // Schema Accessors (defensivo contra undefined)
  getInputNome(k: string): string {
    const inp = this.currentVersion()?.inputsSchema?.[k];
    return inp?.nome || inp?.name || k;
  }

  getInputTipo(k: string): string {
    const inp = this.currentVersion()?.inputsSchema?.[k];
    return inp?.tipo || inp?.type || 'DECIMAL';
  }

  getInputMin(k: string): number {
    const inp = this.currentVersion()?.inputsSchema?.[k];
    return inp?.min !== undefined ? inp.min : 0;
  }

  getInputMax(k: string): number {
    const inp = this.currentVersion()?.inputsSchema?.[k];
    return inp?.max !== undefined ? inp.max : 10;
  }

  getInputObrigatorio(k: string): boolean {
    const inp = this.currentVersion()?.inputsSchema?.[k];
    if (inp?.obrigatorio !== undefined) return inp.obrigatorio;
    if (inp?.required !== undefined) return inp.required;
    return true;
  }

  getInputDescricao(k: string): string {
    const inp = this.currentVersion()?.inputsSchema?.[k];
    return inp?.descricao || inp?.description || '';
  }

  // Ações de Edição
  aoMudarExpressao(novaExpr: string): void {
    this.expression.set(novaExpr);
    if (this.syntaxValid()) {
      this.simularCalculo();
    }
  }

  aoMudarPrecisao(novaPrecisao: number): void {
    this.roundPrecision.set(Number(novaPrecisao));
    if (this.syntaxValid()) {
      this.simularCalculo();
    }
  }

  aoMudarModoArred(novoModo: string): void {
    this.roundMode.set(novoModo);
    if (this.syntaxValid()) {
      this.simularCalculo();
    }
  }

  inserirFuncao(snippet: string): void {
    const atual = this.expression();
    const nova = (atual ? atual + ' ' : '') + snippet;
    this.aoMudarExpressao(nova);
  }

  private sincronizarVersaoOffline(formulaCode: string, versaoAtualizada: FormulaVersion): void {
    const store = this.getOfflineStore();
    const list = store.versions[formulaCode] || [];
    const idx = list.findIndex(item => item.version === versaoAtualizada.version);
    if (idx >= 0) {
      list[idx] = versaoAtualizada;
    } else {
      list.push(versaoAtualizada);
    }
    store.versions[formulaCode] = [...list];
    this.persistirOfflineStore();
  }

  adicionarInputRapido(nome: string): void {
    const v = this.currentVersion();
    const f = this.currentFormula();
    if (!v) return;

    const novoSchema: Record<string, DefinicaoInput> = {
      ...(v.inputsSchema || {}),
      [nome]: {
        nome: nome,
        tipo: 'DECIMAL',
        min: 0,
        max: 10,
        obrigatorio: true,
        descricao: 'Variável detectada automaticamente'
      }
    };

    const versaoAtualizada: FormulaVersion = {
      ...v,
      inputsSchema: novoSchema
    };

    this.versions.update(list => list.map(item => item.version === v.version ? versaoAtualizada : item));
    this.simInputs.update(map => ({ ...map, [nome]: 7.0 }));

    if (this.apiOnline() && f) {
      this.salvarVersaoSilenciosamente();
    } else {
      if (f) this.sincronizarVersaoOffline(f.code, versaoAtualizada);
      this.simularCalculo();
    }
  }

  removerInput(k: string): void {
    const v = this.currentVersion();
    const f = this.currentFormula();
    if (!v?.inputsSchema) return;

    const novoSchema = { ...v.inputsSchema };
    delete novoSchema[k];

    const versaoAtualizada: FormulaVersion = {
      ...v,
      inputsSchema: novoSchema
    };

    this.versions.update(list => list.map(item => item.version === v.version ? versaoAtualizada : item));
    this.simInputs.update(map => {
      const copy = { ...map };
      delete copy[k];
      return copy;
    });

    if (this.apiOnline() && f) {
      this.salvarVersaoSilenciosamente();
    } else {
      if (f) this.sincronizarVersaoOffline(f.code, versaoAtualizada);
      this.simularCalculo();
    }
  }

  salvarVersaoSilenciosamente(): void {
    const v = this.currentVersion();
    const f = this.currentFormula();
    if (!v || !f) return;

    const payload = {
      version: v.version,
      expression: this.expression(),
      inputs_schema: v.inputsSchema,
      rounding_policy: {
        precision: Number(this.roundPrecision()),
        mode: this.roundMode()
      }
    };

    this.formulaService.updateVersion(f.code, v.version, payload).subscribe({
      next: () => {
        this.simularCalculo();
      },
      error: (err) => console.error('Erro ao salvar versão silenciosamente:', err)
    });
  }

  salvarVersao(): void {
    const v = this.currentVersion();
    const f = this.currentFormula();
    if (!v || !f) return;

    const versaoAtualizada: FormulaVersion = {
      ...v,
      expression: this.expression(),
      roundingPolicy: {
        precision: Number(this.roundPrecision()),
        mode: this.roundMode()
      }
    };

    const payload = {
      version: versaoAtualizada.version,
      expression: versaoAtualizada.expression,
      inputs_schema: versaoAtualizada.inputsSchema,
      rounding_policy: versaoAtualizada.roundingPolicy
    };

    if (this.apiOnline()) {
      this.formulaService.updateVersion(f.code, v.version, payload).subscribe({
        next: () => {
          alert('Versão atualizada com sucesso no backend Spring Boot!');
          this.carregarVersoes(f.code);
        },
        error: (err) => alert('Erro ao salvar: ' + (err.error?.error || err.message))
      });
    } else {
      this.versions.update(list => list.map(item => item.version === v.version ? versaoAtualizada : item));
      this.sincronizarVersaoOffline(f.code, versaoAtualizada);
      this.simularCalculo();
      alert('Versão salva localmente no navegador (localStorage)!');
    }
  }

  // Test Harness & Quality Gate
  private getTestStorageKey(code: string, version: string): string {
    return `${code}::${version}`;
  }

  carregarTestes(): void {
    const f = this.currentFormula();
    const v = this.currentVersion();
    if (!f || !v) return;

    if (this.apiOnline()) {
      this.formulaService.getTests(f.code, v.version).subscribe({
        next: (data) => this.testCases.set(data),
        error: () => this.testCases.set([])
      });
    } else {
      const store = this.getOfflineStore();
      const key = this.getTestStorageKey(f.code, v.version);
      this.testCases.set([...(store.tests[key] || [])]);
    }
  }

  rodarTestes(): void {
    const f = this.currentFormula();
    const v = this.currentVersion();
    if (!f || !v) return;

    if (this.apiOnline()) {
      this.formulaService.runTests(f.code, v.version).subscribe({
        next: (report) => this.testReport.set(report),
        error: (err) => alert('Erro ao rodar testes: ' + err.message)
      });
      return;
    }

    // Modo Standalone Client-Side (GitHub Pages / Offline)
    const inicio = performance.now();
    const expr = (this.expression() || '').trim();
    const rp: RoundingPolicy = {
      precision: Number(this.roundPrecision()),
      mode: this.roundMode()
    };
    const avaliador = window.avaliarFormula;
    const casos = this.testCases();
    const itens = casos.map(tc => {
      if (typeof avaliador !== 'function') {
        return {
          testCaseId: tc.id,
          descricao: tc.description,
          passou: false,
          saidaEsperada: tc.expectedOutput,
          saidaObtida: NaN,
          mensagemErro: 'Avaliador client-side indisponível'
        };
      }
      const res = avaliador(expr, tc.inputs, rp);
      if (!res.ok || res.resultado === undefined) {
        return {
          testCaseId: tc.id,
          descricao: tc.description,
          passou: false,
          saidaEsperada: tc.expectedOutput,
          saidaObtida: NaN,
          mensagemErro: res.erro || 'Erro ao avaliar'
        };
      }
      const passou = Math.abs(res.resultado - tc.expectedOutput) < 1e-6;
      return {
        testCaseId: tc.id,
        descricao: tc.description,
        passou,
        saidaEsperada: tc.expectedOutput,
        saidaObtida: res.resultado
      };
    });

    const sucessos = itens.filter(i => i.passou).length;
    const falhas = itens.length - sucessos;
    this.testReport.set({
      total: itens.length,
      sucessos,
      falhas,
      todosPassaram: itens.length > 0 && falhas === 0,
      itens,
      tempoExecucaoMs: Math.max(1, Math.round(performance.now() - inicio))
    });
  }

  publicarVersao(): void {
    const f = this.currentFormula();
    const v = this.currentVersion();
    if (!f || !v) return;

    if (!confirm(`Confirma a publicação oficial da versão ${v.version} de '${f.name}'?`)) {
      return;
    }

    if (this.apiOnline()) {
      this.formulaService.publishVersion(f.code, v.version).subscribe({
        next: () => {
          alert('Versão publicada com sucesso!');
          this.carregarVersoes(f.code);
        },
        error: (err) => alert('Quality Gate rejeitado: ' + (err.error?.error || err.message))
      });
    } else {
      // Executa Quality Gate local antes de permitir publicação
      if (!this.syntaxValid() || !this.contractValid()) {
        alert('Quality Gate rejeitado: corrija a sintaxe e o contrato de variáveis antes de publicar.');
        return;
      }
      this.rodarTestes();
      const rep = this.testReport();
      if (!rep || rep.total === 0) {
        alert('Quality Gate rejeitado: cadastre ao menos 1 caso de teste antes de publicar.');
        return;
      }
      if (!rep.todosPassaram) {
        alert(`Quality Gate rejeitado: ${rep.falhas} teste(s) falharam. Todos devem passar.`);
        return;
      }
      const publicada: FormulaVersion = {
        ...v,
        expression: this.expression(),
        roundingPolicy: { precision: Number(this.roundPrecision()), mode: this.roundMode() },
        status: 'PUBLISHED',
        publishedAt: new Date().toISOString(),
        publishedBy: 'studio_standalone'
      };
      this.versions.update(list => list.map(item => item.version === v.version ? publicada : item));
      this.sincronizarVersaoOffline(f.code, publicada);
      alert('Versão aprovada no Quality Gate e marcada como PUBLISHED localmente!');
    }
  }

  removerTeste(testId: string): void {
    const f = this.currentFormula();
    const v = this.currentVersion();
    if (!f || !v) return;

    if (this.apiOnline()) {
      this.formulaService.deleteTest(f.code, v.version, testId).subscribe({
        next: () => this.carregarTestes()
      });
    } else {
      const novaLista = this.testCases().filter(t => t.id !== testId);
      this.testCases.set(novaLista);
      const store = this.getOfflineStore();
      store.tests[this.getTestStorageKey(f.code, v.version)] = novaLista;
      this.persistirOfflineStore();
      this.testReport.set(null);
    }
  }

  // Simulador
  inicializarSimulador(): void {
    const inputs: Record<string, number> = {};
    for (const k of this.schemaKeys()) {
      inputs[k] = 7.0;
    }
    this.simInputs.set(inputs);
    this.simResult.set(null);
    this.simResultMeta.set('Aguardando simulação');
    if (this.schemaKeys().length > 0) {
      this.simularCalculo();
    }
  }

  atualizarSimInput(k: string, valor: number): void {
    this.simInputs.update(map => ({ ...map, [k]: valor }));
    this.simularCalculo();
  }

  simularCalculo(): void {
    const f = this.currentFormula();
    const v = this.currentVersion();
    if (!f || !v) return;

    const expr = (this.expression() || '').trim();
    if (!expr) {
      this.simResult.set(null);
      this.simResultMeta.set('Fórmula vazia no editor');
      return;
    }

    const rp: RoundingPolicy = {
      precision: Number(this.roundPrecision()),
      mode: this.roundMode()
    };

    if (this.apiOnline()) {
      this.formulaService.simulate(f.code, v.version, this.simInputs(), expr, rp).subscribe({
        next: (res) => {
          this.simResult.set(res.result);
          this.simSteps.set(res.steps || []);
          this.simResultMeta.set(`Versão v${v.version} | Motor Spring Boot (BigDecimal) | Precisão ${this.roundPrecision()}`);
        },
        error: (err) => {
          this.simResult.set(null);
          this.simSteps.set([]);
          this.simResultMeta.set('Erro na simulação: ' + (err.error?.error || err.message));
        }
      });
    } else {
      const avaliador = window.avaliarFormula;
      if (typeof avaliador === 'function') {
        const res = avaliador(expr, this.simInputs(), rp);
        if (res.ok && res.resultado !== undefined) {
          this.simResult.set(res.resultado);
          this.simSteps.set(res.passos || []);
          this.simResultMeta.set(`Versão v${v.version} | Motor Client-Side (Modo Standalone) | Precisão ${this.roundPrecision()} (${this.roundMode()})`);
        } else {
          this.simResult.set(null);
          this.simSteps.set([]);
          this.simResultMeta.set('Erro na simulação: ' + (res.erro || 'Verifique os valores de entrada'));
        }
      } else {
        this.simResult.set(null);
        this.simSteps.set([]);
        this.simResultMeta.set('Avaliador client-side carregando...');
      }
    }
  }

  calcularMeta(): void {
    const f = this.currentFormula();
    const v = this.currentVersion();
    const targetVar = this.targetVariable() || (this.schemaKeys()[0] || '');
    const expr = (this.expression() || '').trim();
    if (!f || !v || !targetVar || !expr) return;

    const min = this.getInputMin(targetVar);
    const max = this.getInputMax(targetVar);
    const meta = Number(this.targetGrade());
    const rp: RoundingPolicy = {
      precision: Number(this.roundPrecision()),
      mode: this.roundMode()
    };

    if (this.apiOnline()) {
      this.formulaService.calculateTarget(
        f.code, v.version, this.simInputs(), targetVar, meta, min, max, expr, rp
      ).subscribe({
        next: (res) => this.targetResult.set(res),
        error: (err) => this.targetResult.set({
          alcancavel: false,
          jaAtingida: false,
          notaNecessaria: null,
          notaComMinimo: null,
          notaComMaximo: null,
          mensagem: 'Erro ao calcular meta: ' + (err.error?.error || err.message)
        })
      });
    } else if (typeof window.calcularNotaNecessaria === 'function') {
      const res = window.calcularNotaNecessaria(expr, this.simInputs(), targetVar, meta, min, max, rp);
      this.targetResult.set(res);
    }
  }

  // Guia & Receitas
  carregarReceita(expr: string): void {
    this.aoMudarExpressao(expr);
    this.activeTab.set('studio');
    alert('Expressão carregada no Editor DSL com sucesso!');
  }

  // Modais Submissões
  submeterNovaFormula(): void {
    const code = this.novoFormulaCode().trim();
    const name = this.novoFormulaName().trim();
    if (!code || !name) return;

    const nova: Formula = {
      code,
      name,
      category: this.novoFormulaCat().trim(),
      description: this.novoFormulaDesc().trim()
    };

    if (this.apiOnline()) {
      this.formulaService.createFormula(nova).subscribe({
        next: () => {
          this.modalNovaFormula.set(false);
          this.carregarFormulas();
        }
      });
    } else {
      const store = this.getOfflineStore();
      store.formulas = [...store.formulas, nova];
      this.persistirOfflineStore();
      this.formulas.set([...store.formulas]);
      this.modalNovaFormula.set(false);
      this.selecionarFormula(nova.code);
    }
  }

  submeterNovaVersao(): void {
    const f = this.currentFormula();
    const vNum = this.novoVersaoNum().trim();
    if (!f || !vNum) return;

    if (this.apiOnline()) {
      const payload = {
        version: vNum,
        expression: this.expression(),
        inputs_schema: this.currentVersion()?.inputsSchema || {},
        rounding_policy: { precision: Number(this.roundPrecision()), mode: this.roundMode() }
      };
      this.formulaService.createVersion(f.code, payload).subscribe({
        next: () => {
          this.modalNovaVersao.set(false);
          this.carregarVersoes(f.code);
        }
      });
    } else {
      const novaVersao: FormulaVersion = {
        id: 'v_' + vNum + '_' + Date.now(),
        formulaCode: f.code,
        version: vNum,
        expression: this.expression(),
        inputsSchema: { ...(this.currentVersion()?.inputsSchema || {}) },
        roundingPolicy: { precision: Number(this.roundPrecision()), mode: this.roundMode() },
        status: 'DRAFT',
        createdAt: new Date().toISOString()
      };
      this.sincronizarVersaoOffline(f.code, novaVersao);
      this.versions.update(list => [...list, novaVersao]);
      this.modalNovaVersao.set(false);
      this.selecionarVersaoObj(novaVersao);
    }
  }

  abrirModalNovoInput(): void {
    this.novoInputNome.set('');
    this.novoInputMin.set(0.0);
    this.novoInputMax.set(10.0);
    this.novoInputReq.set(true);
    this.novoInputDesc.set('');
    this.modalNovoInput.set(true);
  }

  submeterNovoInput(): void {
    const nome = this.novoInputNome().trim();
    const v = this.currentVersion();
    const f = this.currentFormula();
    if (!nome || !v) return;

    const novoSchema: Record<string, DefinicaoInput> = {
      ...(v.inputsSchema || {}),
      [nome]: {
        nome,
        tipo: 'DECIMAL',
        min: Number(this.novoInputMin()),
        max: Number(this.novoInputMax()),
        obrigatorio: this.novoInputReq(),
        descricao: this.novoInputDesc().trim()
      }
    };

    const versaoAtualizada: FormulaVersion = {
      ...v,
      inputsSchema: novoSchema
    };

    this.modalNovoInput.set(false);
    this.versions.update(list => list.map(item => item.version === v.version ? versaoAtualizada : item));
    this.simInputs.update(map => ({ ...map, [nome]: 7.0 }));

    if (this.apiOnline() && f) {
      this.salvarVersaoSilenciosamente();
    } else {
      if (f) this.sincronizarVersaoOffline(f.code, versaoAtualizada);
      this.simularCalculo();
    }
  }

  abrirModalNovoTeste(): void {
    this.novoTesteDesc.set('');
    const inputs: Record<string, number> = {};
    for (const k of this.schemaKeys()) {
      inputs[k] = 7.0;
    }
    this.novoTesteInputs.set(inputs);
    this.novoTesteExp.set(7.5);
    this.modalNovoTeste.set(true);
  }

  atualizarNovoTesteInput(k: string, valor: number): void {
    this.novoTesteInputs.update(map => ({ ...map, [k]: valor }));
  }

  submeterNovoTeste(): void {
    const f = this.currentFormula();
    const v = this.currentVersion();
    const desc = this.novoTesteDesc().trim();
    if (!f || !v || !desc) return;

    const payload = {
      description: desc,
      inputs: this.novoTesteInputs(),
      expected_output: Number(this.novoTesteExp())
    };

    if (this.apiOnline()) {
      this.formulaService.addTest(f.code, v.version, payload).subscribe({
        next: () => {
          this.modalNovoTeste.set(false);
          this.carregarTestes();
        }
      });
    } else {
      const novoCaso: FormulaTestCase = {
        id: 't_' + Date.now(),
        description: desc,
        inputs: { ...payload.inputs },
        expectedOutput: payload.expected_output
      };
      const novaLista = [...this.testCases(), novoCaso];
      this.testCases.set(novaLista);
      const store = this.getOfflineStore();
      store.tests[this.getTestStorageKey(f.code, v.version)] = novaLista;
      this.persistirOfflineStore();
      this.modalNovoTeste.set(false);
    }
  }
}
