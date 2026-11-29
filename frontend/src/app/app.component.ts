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
  RoundingPolicy
} from './services/formula.service';

declare global {
  interface Window {
    validarFormula?: (formula: string) => {
      valida: boolean;
      descricao?: string;
      erro?: string;
      variaveis?: string[];
    };
  }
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

  // Simulador
  readonly simInputs = signal<Record<string, number>>({});
  readonly simResult = signal<number | null>(null);
  readonly simResultMeta = signal<string>('Aguardando simulação');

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
      return `Contrato incompleto: ${unmapped.length} variável(is) usada(s) na fórmula sem definição no schema.`;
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
  // INICIALIZAÇÃO
  // ==========================================

  ngOnInit(): void {
    this.verificarConexaoECarregar();
  }

  verificarConexaoECarregar(): void {
    this.formulaService.checkConnection().subscribe(online => {
      this.apiOnline.set(online);
      this.carregarFormulas();
    });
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
    const mocks: Formula[] = [
      {
        code: 'MEDIA_ANUAL',
        name: 'Média Anual com Recuperação',
        description: 'Calcula a média de duas etapas regulares (N1 e N2). Se menor que 6.0, calcula com a recuperação (REC).',
        category: 'EDUCACAO_BASICA'
      },
      {
        code: 'MEDIA_PONDERADA_GRADUACAO',
        name: 'Média Ponderada da Graduação',
        description: 'P1 peso 2, P2 peso 3 e Trabalhos peso 1.',
        category: 'ENSINO_SUPERIOR'
      }
    ];
    this.formulas.set(mocks);
    this.selecionarFormula(mocks[0].code);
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
    const isPond = code.includes('PONDERADA');
    const mockVersions: FormulaVersion[] = [
      {
        id: 'v1',
        formulaCode: code,
        version: '1.0',
        expression: isPond
          ? '(P1 * 2 + P2 * 3 + TRAB * 1) / 6'
          : 'SE(MEDIA(N1, N2) >= 6, MEDIA(N1, N2), MEDIA(MEDIA(N1, N2), COALESCE(REC, 0)))',
        inputsSchema: isPond
          ? {
              P1: { nome: 'P1', tipo: 'DECIMAL', min: 0, max: 10, obrigatorio: true, descricao: 'Prova 1' },
              P2: { nome: 'P2', tipo: 'DECIMAL', min: 0, max: 10, obrigatorio: true, descricao: 'Prova 2' },
              TRAB: { nome: 'TRAB', tipo: 'DECIMAL', min: 0, max: 10, obrigatorio: true, descricao: 'Trabalhos' }
            }
          : {
              N1: { nome: 'N1', tipo: 'DECIMAL', min: 0, max: 10, obrigatorio: true, descricao: '1º Semestre' },
              N2: { nome: 'N2', tipo: 'DECIMAL', min: 0, max: 10, obrigatorio: true, descricao: '2º Semestre' },
              REC: { nome: 'REC', tipo: 'DECIMAL', min: 0, max: 10, obrigatorio: false, descricao: 'Recuperação' }
            },
        roundingPolicy: { precision: isPond ? 2 : 1, mode: 'HALF_UP' },
        status: 'DRAFT',
        createdAt: new Date().toISOString()
      }
    ];
    this.versions.set(mockVersions);
    this.selecionarVersaoObj(mockVersions[0]);
  }

  selecionarVersaoObj(v: FormulaVersion): void {
    this.selectedVersionNumber.set(v.version);
    this.expression.set(v.expression || '');
    this.roundPrecision.set(v.roundingPolicy?.precision ?? 1);
    this.roundMode.set(v.roundingPolicy?.mode || 'HALF_UP');

    const inputs: Record<string, number> = {};
    const schema = v.inputsSchema || {};
    for (const k of Object.keys(schema)) {
      inputs[k] = 7.0;
    }
    this.simInputs.set(inputs);
    this.simResult.set(null);
    this.simResultMeta.set('Aguardando simulação');

    this.carregarTestes();
    if (this.apiOnline() && Object.keys(schema).length > 0) {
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

  inserirFuncao(snippet: string): void {
    const atual = this.expression();
    const nova = (atual ? atual + ' ' : '') + snippet;
    this.aoMudarExpressao(nova);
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

    v.expression = this.expression();
    v.roundingPolicy = {
      precision: Number(this.roundPrecision()),
      mode: this.roundMode()
    };

    const payload = {
      version: v.version,
      expression: v.expression,
      inputs_schema: v.inputsSchema,
      rounding_policy: v.roundingPolicy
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
      alert('Versão atualizada localmente!');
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
      this.testCases.set([
        { id: 't1', description: 'Aprovado sem recuperação', inputs: { N1: 7.0, N2: 8.0 }, expectedOutput: 7.5 },
        { id: 't2', description: 'Recuperação aprovada', inputs: { N1: 4.0, N2: 4.0, REC: 8.0 }, expectedOutput: 6.0 }
      ]);
    }
  }

  rodarTestes(): void {
    const f = this.currentFormula();
    const v = this.currentVersion();
    if (!f || !v) return;

    if (!this.apiOnline()) {
      alert('Conecte ao backend Spring Boot para executar o Test Harness canônico.');
      return;
    }

    this.formulaService.runTests(f.code, v.version).subscribe({
      next: (report) => this.testReport.set(report),
      error: (err) => alert('Erro ao rodar testes: ' + err.message)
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
      v.status = 'PUBLISHED';
      this.versions.update(list => [...list]);
      alert('Versão marcada como PUBLISHED no Studio.');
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
      this.testCases.update(list => list.filter(t => t.id !== testId));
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
    if (this.apiOnline() && this.schemaKeys().length > 0) {
      this.simularCalculo();
    }
  }

  atualizarSimInput(k: string, valor: number): void {
    this.simInputs.update(map => ({ ...map, [k]: valor }));
    if (this.apiOnline()) {
      this.simularCalculo();
    }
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
          this.simResultMeta.set(`Versão v${v.version} | Motor Spring Boot (BigDecimal) | Precisão ${this.roundPrecision()}`);
        },
        error: (err) => {
          this.simResult.set(null);
          this.simResultMeta.set('Erro na simulação: ' + (err.error?.error || err.message));
        }
      });
    } else {
      this.simResultMeta.set('Inicie o servidor Spring Boot na porta 8080 para simulação determinística oficial.');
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
      this.formulas.update(list => [...list, nova]);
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
        id: 'v_' + vNum,
        formulaCode: f.code,
        version: vNum,
        expression: this.expression(),
        inputsSchema: this.currentVersion()?.inputsSchema || {},
        roundingPolicy: { precision: Number(this.roundPrecision()), mode: this.roundMode() },
        status: 'DRAFT',
        createdAt: new Date().toISOString()
      };
      this.versions.update(list => [...list, novaVersao]);
      this.modalNovaVersao.set(false);
      this.selecionarVersao(vNum);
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
    if (!nome || !v) return;

    if (!v.inputsSchema) v.inputsSchema = {};
    v.inputsSchema[nome] = {
      nome,
      tipo: 'DECIMAL',
      min: Number(this.novoInputMin()),
      max: Number(this.novoInputMax()),
      obrigatorio: this.novoInputReq(),
      descricao: this.novoInputDesc().trim()
    };
    this.modalNovoInput.set(false);
    this.versions.update(list => [...list]);
    this.inicializarSimulador();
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
      this.testCases.update(list => [
        ...list,
        { id: 't_' + Date.now(), description: desc, inputs: payload.inputs, expectedOutput: payload.expected_output }
      ]);
      this.modalNovoTeste.set(false);
    }
  }
}
