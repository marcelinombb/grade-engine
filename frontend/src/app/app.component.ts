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
  PassoDeCalculo
} from './services/formula.service';
import { ToastService, ToastTipo } from './services/toast.service';
import { OfflineStoreService } from './services/offline-store.service';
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
      tipoSaida?: 'NUMERIC' | 'TEXT';
      literaisTexto?: string[];
    };
    avaliarFormula?: (
      formula: string,
      inputs: Record<string, number>,
      roundingPolicy?: { precision?: number; mode?: string }
    ) => {
      ok: boolean;
      tipoSaida?: 'NUMERIC' | 'TEXT';
      resultType?: 'NUMERIC' | 'CATEGORICAL';
      resultado?: number | null;
      resultadoTexto?: string | null;
      passos?: PassoDeCalculo[];
      trilha?: TrilhaExecucaoVisual;
      erro?: string;
    };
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

  // Editor DSL, Contrato de Saída e Arredondamento
  readonly expression = signal<string>('');
  readonly roundPrecision = signal<number>(1);
  readonly roundMode = signal<string>('HALF_UP');
  readonly outputType = signal<'NUMERIC' | 'CATEGORICAL'>('NUMERIC');
  readonly allowedOutputsInput = signal<string>('');

  // Test Harness
  readonly testCases = signal<FormulaTestCase[]>([]);
  readonly testReport = signal<RelatorioTestes | null>(null);

  // Simulador & Passo a Passo
  readonly simInputs = signal<Record<string, number>>({});
  readonly simResult = signal<number | null>(null);
  readonly simResultText = signal<string | null>(null);
  readonly simResultType = signal<'NUMERIC' | 'CATEGORICAL'>('NUMERIC');
  readonly simError = signal<string>('');
  readonly simSteps = signal<PassoDeCalculo[]>([]);

  // Toasts (Notificações modernas sem alert)
  readonly toasts = this.toastService.toasts;

  // Navegação e Modo do Editor
  readonly activeTab = signal<'studio' | 'testes' | 'historico' | 'guia'>('studio');
  readonly editorMode = signal<'visual' | 'codigo'>('visual');
  readonly inspectorTab = signal<'entradas' | 'passos'>('entradas');
  readonly inspectorCollapsed = signal<boolean>(false);
  readonly blocklyCanUndo = signal<boolean>(false);
  readonly blocklyCanRedo = signal<boolean>(false);
  readonly blocklyCommand = signal<{ type: 'undo' | 'redo' | 'organize'; seq: number } | null>(null);

  alternarInspetor(): void {
    this.inspectorCollapsed.update(v => !v);
  }

  executarComandoBlockly(type: 'undo' | 'redo' | 'organize'): void {
    this.blocklyCommand.update(prev => ({ type, seq: (prev?.seq ?? 0) + 1 }));
  }

  aoMudarUndoRedoBlockly(state: { canUndo: boolean; canRedo: boolean }): void {
    this.blocklyCanUndo.set(state.canUndo);
    this.blocklyCanRedo.set(state.canRedo);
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
  readonly novoTesteExpText = signal<string>('APROVADO');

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

  readonly allowedOutputs = computed<string[]>(() =>
    this.allowedOutputsInput()
      .split(',')
      .map(s => s.trim())
      .filter((s, idx, arr) => s.length > 0 && arr.indexOf(s) === idx)
  );

  readonly isCategorical = computed<boolean>(() => this.outputType() === 'CATEGORICAL');

  readonly validationResult = computed(() => {
    const expr = (this.expression() || '').trim();
    if (!expr) {
      return { valida: true, descricao: 'Digite uma fórmula para validar.', variaveis: [], tipoSaida: 'NUMERIC' as const, literaisTexto: [] as string[] };
    }
    const validador = window.validarFormula;
    if (typeof validador === 'function') {
      return validador(expr);
    }
    return { valida: true, descricao: 'Validador carregando...', variaveis: [], tipoSaida: 'NUMERIC' as const, literaisTexto: [] as string[] };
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

  readonly outputContractError = computed<string>(() => {
    const res = this.validationResult();
    if (!res.valida || !(this.expression() || '').trim()) return '';
    const inferido = res.tipoSaida || 'NUMERIC';
    if (this.outputType() === 'CATEGORICAL' && inferido !== 'TEXT') {
      return 'Contrato CATEGORICAL exige que todos os ramos retornem texto.';
    }
    if (this.outputType() === 'NUMERIC' && inferido !== 'NUMERIC') {
      return 'Contrato NUMERIC não aceita retorno textual.';
    }
    if (this.outputType() === 'CATEGORICAL') {
      const cat = this.allowedOutputs();
      if (cat.length > 0) {
        const fora = (res.literaisTexto || []).filter(lit => !cat.includes(lit));
        if (fora.length > 0) {
          return `Literal(is) fora do catálogo permitido: ${fora.join(', ')}.`;
        }
      }
    }
    return '';
  });

  readonly contractValid = computed(() => this.unmappedVariables().length === 0 && !this.outputContractError());

  readonly contractMessage = computed(() => {
    if (this.outputContractError()) {
      return this.outputContractError();
    }
    const unmapped = this.unmappedVariables();
    if (unmapped.length > 0) {
      const lista = unmapped.join(', ');
      return `Contrato incompleto: ${unmapped.length} variável(is) sem definição no schema (${lista}).`;
    }
    return 'Contrato válido: todas as variáveis e tipo de saída estão consistentes.';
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
    this.outputType.set(v.outputType || 'NUMERIC');
    this.allowedOutputsInput.set((v.allowedOutputs || []).join(', '));
    this.testReport.set(null);

    const inputs: Record<string, number> = {};
    const schema = v.inputsSchema || {};
    const keys = Object.keys(schema);
    for (const k of keys) {
      const max = schema[k]?.max ?? 10;
      inputs[k] = max > 10 ? Math.round(max * 0.8) : 7.0;
    }
    this.simInputs.set(inputs);
    this.simResult.set(null);
    this.simResultText.set(null);
    this.simResultType.set(v.outputType || 'NUMERIC');
    this.simSteps.set([]);
    this.simError.set('');
    this.blocklyCanUndo.set(false);
    this.blocklyCanRedo.set(false);

    this.carregarTestes();
    if ((v.expression || '').trim()) {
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

  getInputMin(k: string): number {
    const inp = this.currentVersion()?.inputsSchema?.[k];
    return inp?.min !== undefined ? inp.min : 0;
  }

  getInputMax(k: string): number {
    const inp = this.currentVersion()?.inputsSchema?.[k];
    return inp?.max !== undefined ? inp.max : 10;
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

  aoMudarOutputType(novoTipo: 'NUMERIC' | 'CATEGORICAL'): void {
    this.outputType.set(novoTipo);
    if (this.syntaxValid()) {
      this.simularCalculo();
    }
  }

  aoMudarAllowedOutputs(texto: string): void {
    this.allowedOutputsInput.set(texto);
  }

  badgeSituacaoClass(texto: string | null | undefined): string {
    const val = (texto || '').trim().toUpperCase();
    if (!val) return 'status-cat-neutral';
    if (['APROVADO', 'SS', 'MS', 'MM', 'A', 'B'].includes(val)) return 'status-cat-ok';
    if (['EXAME', 'REC', 'RECUPERACAO', 'C'].includes(val)) return 'status-cat-warn';
    if (val.startsWith('REPROVADO') || ['SR', 'MI', 'II', 'D', 'F'].includes(val)) return 'status-cat-err';
    return 'status-cat-neutral';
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
      },
      output_type: this.outputType(),
      allowed_outputs: this.allowedOutputs()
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
      },
      outputType: this.outputType(),
      allowedOutputs: this.allowedOutputs()
    };

    const payload = {
      version: versaoAtualizada.version,
      expression: versaoAtualizada.expression,
      inputs_schema: versaoAtualizada.inputsSchema,
      rounding_policy: versaoAtualizada.roundingPolicy,
      output_type: versaoAtualizada.outputType,
      allowed_outputs: versaoAtualizada.allowedOutputs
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
      const ehCategorico = this.isCategorical() || (tc.expectedText !== undefined && tc.expectedText !== null);
      if (typeof avaliador !== 'function') {
        return {
          testCaseId: tc.id,
          descricao: tc.description,
          passou: false,
          saidaEsperada: tc.expectedOutput ?? null,
          saidaObtida: null,
          esperadoTexto: tc.expectedText ?? null,
          obtidoTexto: null,
          mensagemErro: 'Avaliador client-side indisponível'
        };
      }
      const res = avaliador(expr, tc.inputs, rp);
      if (!res.ok) {
        return {
          testCaseId: tc.id,
          descricao: tc.description,
          passou: false,
          saidaEsperada: tc.expectedOutput ?? null,
          saidaObtida: null,
          esperadoTexto: tc.expectedText ?? null,
          obtidoTexto: null,
          mensagemErro: res.erro || 'Erro ao avaliar'
        };
      }
      if (ehCategorico) {
        const obtidoTexto = res.resultadoTexto ?? (res.resultado !== null && res.resultado !== undefined ? String(res.resultado) : null);
        const esperadoTexto = tc.expectedText ?? null;
        const passou = esperadoTexto !== null && res.resultType === 'CATEGORICAL' && obtidoTexto === esperadoTexto;
        return {
          testCaseId: tc.id,
          descricao: tc.description,
          passou,
          saidaEsperada: null,
          saidaObtida: null,
          esperadoTexto,
          obtidoTexto
        };
      }
      if (res.resultado === null || res.resultado === undefined) {
        return {
          testCaseId: tc.id,
          descricao: tc.description,
          passou: false,
          saidaEsperada: tc.expectedOutput ?? null,
          saidaObtida: null,
          esperadoTexto: null,
          obtidoTexto: res.resultadoTexto ?? null,
          mensagemErro: 'Fórmula retornou texto para caso de teste numérico'
        };
      }
      const esperadoNum = tc.expectedOutput ?? 0;
      const passou = Math.abs(res.resultado - esperadoNum) < 1e-6;
      return {
        testCaseId: tc.id,
        descricao: tc.description,
        passou,
        saidaEsperada: esperadoNum,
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
        outputType: this.outputType(),
        allowedOutputs: this.allowedOutputs(),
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
      this.simResultText.set(null);
      this.simResultType.set(this.outputType());
      this.simSteps.set([]);
      this.simError.set('');
      return;
    }

    const rp: RoundingPolicy = {
      precision: Number(this.roundPrecision()),
      mode: this.roundMode()
    };

    if (this.apiOnline()) {
      this.formulaService.simulate(f.code, v.version, this.simInputs(), expr, rp).subscribe({
        next: (res) => {
          const tipo = res.resultType === 'CATEGORICAL' ? 'CATEGORICAL' : 'NUMERIC';
          this.simResultType.set(tipo);
          this.simResult.set(tipo === 'NUMERIC' ? res.result : null);
          this.simResultText.set(tipo === 'CATEGORICAL' ? (res.resultText ?? null) : null);
          this.simSteps.set(res.steps || []);
          this.simError.set('');
        },
        error: (err) => {
          this.simResult.set(null);
          this.simResultText.set(null);
          this.simSteps.set([]);
          this.simError.set(err.error?.error || err.message || 'Erro ao simular');
        }
      });
    } else {
      const avaliador = window.avaliarFormula;
      if (typeof avaliador === 'function') {
        const res = avaliador(expr, this.simInputs(), rp);
        if (res.ok) {
          const tipo = res.resultType === 'CATEGORICAL' || res.tipoSaida === 'TEXT' ? 'CATEGORICAL' : 'NUMERIC';
          this.simResultType.set(tipo);
          this.simResult.set(tipo === 'NUMERIC' ? (res.resultado ?? null) : null);
          this.simResultText.set(tipo === 'CATEGORICAL' ? (res.resultadoTexto ?? null) : null);
          this.simSteps.set(res.passos || []);
          this.simError.set('');
        } else {
          this.simResult.set(null);
          this.simResultText.set(null);
          this.simSteps.set([]);
          this.simError.set(res.erro || 'Verifique os valores de entrada');
        }
      } else {
        this.simResult.set(null);
        this.simResultText.set(null);
        this.simSteps.set([]);
        this.simError.set('');
      }
    }
  }

  // Guia & Receitas
  carregarReceita(expr: string): void {
    const val = window.validarFormula?.(expr);
    if (val?.valida && val.tipoSaida === 'TEXT' && this.outputType() !== 'CATEGORICAL') {
      this.outputType.set('CATEGORICAL');
      this.mostrarToast('Receita categórica carregada — tipo de saída ajustado para CATEGORICAL.', 'info');
    } else if (val?.valida && val.tipoSaida === 'NUMERIC' && this.outputType() !== 'NUMERIC') {
      this.outputType.set('NUMERIC');
      this.allowedOutputsInput.set('');
      this.mostrarToast('Receita numérica carregada — tipo de saída ajustado para NUMERIC.', 'info');
    } else {
      this.mostrarToast('Receita carregada no Editor DSL!', 'info');
    }
    this.aoMudarExpressao(expr);
    this.activeTab.set('studio');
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
        rounding_policy: { precision: Number(this.roundPrecision()), mode: this.roundMode() },
        output_type: this.outputType(),
        allowed_outputs: this.allowedOutputs()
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
        outputType: this.outputType(),
        allowedOutputs: this.allowedOutputs(),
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
    const schema = this.currentVersion()?.inputsSchema || {};
    for (const k of this.schemaKeys()) {
      const max = schema[k]?.max ?? 10;
      inputs[k] = max > 10 ? Math.round(max * 0.8) : 7.0;
    }
    this.novoTesteInputs.set(inputs);
    this.novoTesteExp.set(7.5);
    const cat = this.allowedOutputs();
    this.novoTesteExpText.set(cat.length > 0 ? cat[0] : 'APROVADO');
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

    const ehCat = this.isCategorical();
    const expectedText = this.novoTesteExpText().trim();
    if (ehCat && !expectedText) return;

    const payload = ehCat
      ? {
          description: desc,
          inputs: this.novoTesteInputs(),
          expected_text: expectedText
        }
      : {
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
        ...(ehCat ? { expectedText } : { expectedOutput: Number(this.novoTesteExp()) })
      };
      const novaLista = [...this.testCases(), novoCaso];
      this.testCases.set(novaLista);
      this.offlineStore.salvarTestes(f.code, v.version, novaLista);
      this.modalNovoTeste.set(false);
    }
  }
}
