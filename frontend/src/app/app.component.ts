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
import { ToastService, ToastTipo } from './services/toast.service';
import { OfflineStoreService } from './services/offline-store.service';
import { GovernanceService, ShadowRunSummary } from './services/governance.service';
import { GuiaFormulasComponent } from './components/guia-formulas/guia-formulas.component';
import { BlocklyFormulaBuilderComponent } from './components/blockly-builder/blockly-formula-builder.component';
import { AstNode, TrilhaExecucaoVisual } from './models/visual-formula.model';

declare global {
  interface Window {
    validarFormula?: (formula: string) => {
      valida: boolean;
      descricao?: string;
      erro?: string;
      variaveis?: string[];
      ast?: AstNode;
    };
    avaliarFormula?: (
      formula: string,
      inputs: Record<string, number>,
      roundingPolicy?: { precision?: number; mode?: string }
    ) => {
      ok: boolean;
      resultado?: number;
      passos?: PassoDeCalculo[];
      trilha?: TrilhaExecucaoVisual;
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

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [CommonModule, FormsModule, GuiaFormulasComponent, BlocklyFormulaBuilderComponent],
  templateUrl: './app.component.html'
})
export class AppComponent implements OnInit {
  private formulaService = inject(FormulaService);
  private toastService = inject(ToastService);
  private offlineStore = inject(OfflineStoreService);
  private governance = inject(GovernanceService);

  // ==========================================
  // SIGNALS STATE (Angular 20 Signals First)
  // ==========================================

  // Conectividade com API
  readonly apiOnline = signal<boolean>(false);
  readonly modalConfigApi = signal<boolean>(false);
  readonly apiUrlInput = signal<string>('');
  readonly apiCheckLoading = signal<boolean>(false);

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

  // Toasts (Notificações modernas sem alert)
  readonly toasts = this.toastService.toasts;

  // Comparador de Impacto entre Versões (Shadow Run Pedagógico)
  readonly shadowBaseVersion = signal<string>('');
  readonly shadowCandidateVersion = signal<string>('__EDITOR__');
  readonly shadowPassingGrade = signal<number>(6.0);
  readonly shadowReport = signal<ShadowRunSummary | null>(null);

  // Navegação e Modo do Editor
  readonly activeTab = signal<'studio' | 'testes' | 'simulador' | 'historico' | 'guia'>('studio');
  readonly editorMode = signal<'visual' | 'codigo' | 'dividido'>('visual');
  readonly inspectorTab = signal<'schema' | 'memorial' | 'meta'>('schema');
  readonly inspectorCollapsed = signal<boolean>(false);

  alternarInspetor(): void {
    this.inspectorCollapsed.update(v => !v);
  }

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

  readonly liveTrace = computed<TrilhaExecucaoVisual | null>(() => {
    const expr = (this.expression() || '').trim();
    if (!expr || !this.syntaxValid()) return null;
    const avaliador = window.avaliarFormula;
    if (typeof avaliador !== 'function') return null;
    const res = avaliador(expr, this.simInputs(), {
      precision: Number(this.roundPrecision()),
      mode: this.roundMode()
    });
    return res.ok && res.trilha ? res.trilha : null;
  });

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

  readonly historyDslSpec = computed(() => this.governance.gerarEspecificacaoFormal(this.currentVersion()));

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
    this.offlineStore.restaurarDemo();
    this.modalConfigApi.set(false);
    if (!this.apiOnline()) {
      this.carregarMockFallback();
    }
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
    const formulas = this.offlineStore.obterStore().formulas;
    this.formulas.set([...formulas]);
    if (formulas.length > 0) {
      this.selecionarFormula(formulas[0].code);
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
    const list = this.offlineStore.garantirVersoes(code);
    this.versions.set(list);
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
    this.shadowBaseVersion.set(v.version);
    this.shadowReport.set(null);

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
    this.offlineStore.sincronizarVersao(formulaCode, versaoAtualizada);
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
          this.mostrarToast('Versão atualizada com sucesso no backend Spring Boot!', 'success');
          this.carregarVersoes(f.code);
        },
        error: (err) => this.mostrarToast('Erro ao salvar: ' + (err.error?.error || err.message), 'error')
      });
    } else {
      this.versions.update(list => list.map(item => item.version === v.version ? versaoAtualizada : item));
      this.sincronizarVersaoOffline(f.code, versaoAtualizada);
      this.simularCalculo();
      this.mostrarToast('Versão salva localmente no navegador (localStorage)!', 'success');
    }
  }

  // Test Harness & Quality Gate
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
      this.testCases.set(this.offlineStore.listarTestes(f.code, v.version));
    }
  }

  rodarTestes(): void {
    const f = this.currentFormula();
    const v = this.currentVersion();
    if (!f || !v) return;

    if (this.apiOnline()) {
      this.formulaService.runTests(f.code, v.version).subscribe({
        next: (report) => {
          this.testReport.set(report);
          this.mostrarToast(
            report.todosPassaram ? `Quality Gate aprovado (${report.sucessos}/${report.total})!` : `Quality Gate com ${report.falhas} falha(s).`,
            report.todosPassaram ? 'success' : 'warning'
          );
        },
        error: (err) => this.mostrarToast('Erro ao rodar testes: ' + err.message, 'error')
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
          this.mostrarToast(`Versão v${v.version} publicada com sucesso!`, 'success');
          this.carregarVersoes(f.code);
        },
        error: (err) => this.mostrarToast('Quality Gate rejeitado: ' + (err.error?.error || err.message), 'error')
      });
    } else {
      // Executa Quality Gate local antes de permitir publicação
      if (!this.syntaxValid() || !this.contractValid()) {
        this.mostrarToast('Quality Gate rejeitado: corrija a sintaxe e o contrato de variáveis.', 'error');
        return;
      }
      this.rodarTestes();
      const rep = this.testReport();
      if (!rep || rep.total === 0) {
        this.mostrarToast('Quality Gate rejeitado: cadastre ao menos 1 caso de teste.', 'warning');
        return;
      }
      if (!rep.todosPassaram) {
        this.mostrarToast(`Quality Gate rejeitado: ${rep.falhas} teste(s) falharam.`, 'error');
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
      this.mostrarToast(`Versão v${v.version} aprovada e marcada como PUBLISHED!`, 'success');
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
      this.offlineStore.salvarTestes(f.code, v.version, novaLista);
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
    this.mostrarToast('Receita carregada no Editor DSL!', 'info');
  }

  // Toast Notifications (Signals)
  mostrarToast(mensagem: string, tipo: ToastTipo = 'info'): void {
    this.toastService.mostrar(mensagem, tipo);
  }

  fecharToast(id: number): void {
    this.toastService.fechar(id);
  }

  // Clique-para-inserir variável do Schema no Editor
  inserirVariavelNoEditor(nome: string): void {
    if (this.editorMode() === 'visual') {
      this.mostrarToast(`Variável '${nome}' disponível nos seletores do Construtor Visual.`, 'info');
      return;
    }
    this.inserirFuncao(nome);
    this.mostrarToast(`Variável '${nome}' inserida no editor.`, 'info');
  }

  // Exportar Ata / Ficha de Governança (Markdown e JSON)
  exportarAtaMarkdown(): void {
    const f = this.currentFormula();
    const v = this.currentVersion();
    if (!f || !v) return;
    this.governance.exportarAtaMarkdown(f, v, this.historyDslSpec(), this.politicaAtual(), this.testCases());
    this.mostrarToast('Ata de Governança (Markdown) exportada!', 'success');
  }

  exportarAtaJson(): void {
    const f = this.currentFormula();
    const v = this.currentVersion();
    if (!f || !v) return;
    this.governance.exportarFichaJson(f, v, this.expression(), this.politicaAtual(), this.testCases(), this.testReport());
    this.mostrarToast('Ficha de Governança (JSON) exportada!', 'success');
  }

  private politicaAtual(): RoundingPolicy {
    return { precision: Number(this.roundPrecision()), mode: this.roundMode() };
  }

  // Comparador de Impacto entre Versões (Shadow Run Pedagógico)
  executarShadowRun(): void {
    const avaliador = window.avaliarFormula;
    if (typeof avaliador !== 'function') {
      this.mostrarToast('Motor de avaliação indisponível.', 'error');
      return;
    }

    const baseVer = this.versions().find(item => item.version === this.shadowBaseVersion()) || this.currentVersion();
    if (!baseVer) return;

    const candKey = this.shadowCandidateVersion();
    const candVer = candKey === '__EDITOR__' ? null : this.versions().find(item => item.version === candKey);
    const candExpr = (candVer ? candVer.expression : this.expression() || '').trim();

    if (!baseVer.expression || !candExpr) {
      this.mostrarToast('Selecione uma versão base e uma candidata válidas.', 'warning');
      return;
    }

    const rpBase = baseVer.roundingPolicy || { precision: 1, mode: 'HALF_UP' };
    const rpCand = candVer ? (candVer.roundingPolicy || rpBase) : this.politicaAtual();

    const relatorio = this.governance.executarShadowRun(
      avaliador,
      this.currentVersion()?.inputsSchema || {},
      baseVer.expression,
      rpBase,
      candExpr,
      rpCand,
      Number(this.shadowPassingGrade())
    );
    this.shadowReport.set(relatorio);
    this.mostrarToast('Comparação concluída em ' + relatorio.total + ' alunos simulados.', 'success');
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
      this.formulas.set(this.offlineStore.adicionarFormula(nova));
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
      this.offlineStore.salvarTestes(f.code, v.version, novaLista);
      this.modalNovoTeste.set(false);
    }
  }
}
