import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import {
  FormulaService,
  Formula,
  FormulaVersion,
  DefinicaoInput,
  FormulaTestCase,
  RelatorioTestes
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

  // Estado da Conexão
  apiOnline = false;

  // Fórmulas e Versões
  formulas: Formula[] = [];
  selectedFormulaCode = '';
  currentFormula: Formula | null = null;

  versions: FormulaVersion[] = [];
  selectedVersionNumber = '';
  currentVersion: FormulaVersion | null = null;

  // Editor DSL
  expression = '';
  roundPrecision = 1;
  roundMode = 'HALF_UP';
  syntaxValid = true;
  syntaxDesc = '';
  syntaxError = '';
  contractMessage = '';
  contractValid = true;
  unmappedVariables: string[] = [];

  // Casos de Teste & Harness
  testCases: FormulaTestCase[] = [];
  testReport: RelatorioTestes | null = null;

  // Simulador
  simInputs: Record<string, number> = {};
  simResult: number | null = null;
  simResultMeta = 'Aguardando simulação';

  // Histórico & Auditoria
  selectedHistoryVersion: FormulaVersion | null = null;
  historyDslSpec = '';

  // Abas
  activeTab: 'studio' | 'testes' | 'simulador' | 'historico' | 'guia' = 'studio';

  // Modais
  modalNovaFormula = false;
  novoFormulaCode = '';
  novoFormulaName = '';
  novoFormulaCat = 'EDUCACAO_BASICA';
  novoFormulaDesc = '';

  modalNovaVersao = false;
  novoVersaoNum = '';

  modalNovoInput = false;
  novoInputNome = '';
  novoInputMin = 0.0;
  novoInputMax = 10.0;
  novoInputReq = true;
  novoInputDesc = '';

  modalNovoTeste = false;
  novoTesteDesc = '';
  novoTesteInputs: Record<string, number> = {};
  novoTesteExp = 7.5;

  ngOnInit(): void {
    this.verificarConexaoECarregar();
  }

  verificarConexaoECarregar(): void {
    this.formulaService.checkConnection().subscribe(online => {
      this.apiOnline = online;
      this.carregarFormulas();
    });
  }

  carregarFormulas(): void {
    if (this.apiOnline) {
      this.formulaService.getFormulas().subscribe({
        next: (data) => {
          this.formulas = data;
          if (this.formulas.length > 0) {
            this.selecionarFormula(this.formulas[0].code);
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
    this.formulas = [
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
    this.selecionarFormula(this.formulas[0].code);
  }

  selecionarFormula(code: string): void {
    this.selectedFormulaCode = code;
    this.currentFormula = this.formulas.find(f => f.code === code) || this.formulas[0];
    this.carregarVersoes(code);
  }

  carregarVersoes(code: string): void {
    if (this.apiOnline) {
      this.formulaService.getVersions(code).subscribe({
        next: (data) => {
          this.versions = data;
          if (this.versions.length > 0) {
            this.selecionarVersao(this.versions[0].version);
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
    this.versions = [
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
    this.selecionarVersao(this.versions[0].version);
  }

  selecionarVersao(versionNumber: string): void {
    this.selectedVersionNumber = versionNumber;
    this.currentVersion = this.versions.find(v => v.version === versionNumber) || this.versions[0];

    this.expression = this.currentVersion.expression || '';
    if (this.currentVersion.roundingPolicy) {
      this.roundPrecision = this.currentVersion.roundingPolicy.precision || 1;
      this.roundMode = this.currentVersion.roundingPolicy.mode || 'HALF_UP';
    }

    this.validarExpressaoEmTempoReal();
    this.carregarTestes();
    this.atualizarDslSpec(this.currentVersion);
    this.inicializarSimulador();
  }

  // Schema Helpers (eliminando qualquer undefined)
  getSchemaKeys(): string[] {
    return this.currentVersion?.inputsSchema ? Object.keys(this.currentVersion.inputsSchema) : [];
  }

  getInputNome(k: string): string {
    const inp = this.currentVersion?.inputsSchema?.[k];
    return inp?.nome || inp?.name || k;
  }

  getInputTipo(k: string): string {
    const inp = this.currentVersion?.inputsSchema?.[k];
    return inp?.tipo || inp?.type || 'DECIMAL';
  }

  getInputMin(k: string): number {
    const inp = this.currentVersion?.inputsSchema?.[k];
    return inp?.min !== undefined ? inp.min : 0;
  }

  getInputMax(k: string): number {
    const inp = this.currentVersion?.inputsSchema?.[k];
    return inp?.max !== undefined ? inp.max : 10;
  }

  getInputObrigatorio(k: string): boolean {
    const inp = this.currentVersion?.inputsSchema?.[k];
    if (inp?.obrigatorio !== undefined) return inp.obrigatorio;
    if (inp?.required !== undefined) return inp.required;
    return true;
  }

  getInputDescricao(k: string): string {
    const inp = this.currentVersion?.inputsSchema?.[k];
    return inp?.descricao || inp?.description || '';
  }

  // Validação em Tempo Real
  validarExpressaoEmTempoReal(): void {
    const expr = (this.expression || '').trim();
    if (!expr) {
      this.syntaxValid = true;
      this.syntaxDesc = 'Digite uma fórmula para validar a sintaxe.';
      this.contractMessage = '';
      this.unmappedVariables = [];
      return;
    }

    const validador = window.validarFormula;
    if (typeof validador === 'function') {
      const res = validador(expr);
      this.syntaxValid = res.valida;
      if (res.valida) {
        this.syntaxDesc = res.descricao || '';
        this.syntaxError = '';

        // Contrato
        const schema = this.currentVersion?.inputsSchema || {};
        const schemaKeys = new Set(Object.keys(schema).map(k => k.toUpperCase()));
        this.unmappedVariables = (res.variaveis || []).filter(v => !schemaKeys.has(v.toUpperCase()));

        if (this.unmappedVariables.length > 0) {
          this.contractValid = false;
          this.contractMessage = `Contrato incompleto: ${this.unmappedVariables.length} variável(is) usada(s) sem definição no schema.`;
        } else {
          this.contractValid = true;
          this.contractMessage = 'Contrato válido: todas as variáveis estão declaradas no schema.';
        }
      } else {
        this.syntaxError = res.erro || 'Erro de sintaxe';
        this.contractMessage = '';
        this.unmappedVariables = [];
      }
    }
  }

  inserirFuncao(snippet: string): void {
    this.expression = (this.expression ? this.expression + ' ' : '') + snippet;
    this.validarExpressaoEmTempoReal();
  }

  adicionarInputRapido(nome: string): void {
    if (!this.currentVersion) return;
    if (!this.currentVersion.inputsSchema) this.currentVersion.inputsSchema = {};
    this.currentVersion.inputsSchema[nome] = {
      nome: nome,
      tipo: 'DECIMAL',
      min: 0,
      max: 10,
      obrigatorio: true,
      descricao: 'Variável detectada automaticamente'
    };
    this.validarExpressaoEmTempoReal();
    this.inicializarSimulador();
  }

  removerInput(k: string): void {
    if (!this.currentVersion?.inputsSchema) return;
    delete this.currentVersion.inputsSchema[k];
    this.validarExpressaoEmTempoReal();
    this.inicializarSimulador();
  }

  salvarVersao(): void {
    if (!this.currentVersion || !this.currentFormula) return;
    this.currentVersion.expression = this.expression;
    this.currentVersion.roundingPolicy = {
      precision: Number(this.roundPrecision),
      mode: this.roundMode
    };

    if (this.apiOnline) {
      const payload = {
        version: this.currentVersion.version,
        expression: this.currentVersion.expression,
        inputs_schema: this.currentVersion.inputsSchema,
        rounding_policy: this.currentVersion.roundingPolicy
      };
      this.formulaService.createVersion(this.currentFormula.code, payload).subscribe({
        next: () => {
          alert('Versão atualizada com sucesso no backend!');
          this.carregarVersoes(this.currentFormula!.code);
        },
        error: (err) => alert('Erro ao salvar: ' + (err.error?.error || err.message))
      });
    } else {
      alert('Versão atualizada localmente!');
    }
  }

  // Test Harness
  carregarTestes(): void {
    if (!this.currentFormula || !this.currentVersion) return;
    if (this.apiOnline) {
      this.formulaService.getTests(this.currentFormula.code, this.currentVersion.version).subscribe({
        next: (data) => this.testCases = data,
        error: () => this.testCases = []
      });
    } else {
      this.testCases = [
        {
          id: 't1',
          description: 'Aprovado sem recuperação',
          inputs: { N1: 7.0, N2: 8.0 },
          expectedOutput: 7.5
        },
        {
          id: 't2',
          description: 'Recuperação aprovada',
          inputs: { N1: 4.0, N2: 4.0, REC: 8.0 },
          expectedOutput: 6.0
        }
      ];
    }
  }

  rodarTestes(): void {
    if (!this.currentFormula || !this.currentVersion) return;
    if (!this.apiOnline) {
      alert('Conecte ao backend Spring Boot para executar o Test Harness canônico.');
      return;
    }

    this.formulaService.runTests(this.currentFormula.code, this.currentVersion.version).subscribe({
      next: (report) => {
        this.testReport = report;
      },
      error: (err) => alert('Erro ao rodar testes: ' + err.message)
    });
  }

  publicarVersao(): void {
    if (!this.currentFormula || !this.currentVersion) return;
    if (!confirm(`Confirma a publicação oficial da versão ${this.currentVersion.version} de '${this.currentFormula.name}'?`)) {
      return;
    }

    if (this.apiOnline) {
      this.formulaService.publishVersion(this.currentFormula.code, this.currentVersion.version).subscribe({
        next: () => {
          alert('Versão publicada com sucesso!');
          this.carregarVersoes(this.currentFormula!.code);
        },
        error: (err) => alert('Quality Gate rejeitado: ' + (err.error?.error || err.message))
      });
    } else {
      this.currentVersion.status = 'PUBLISHED';
      alert('Versão marcada como PUBLISHED no Studio.');
    }
  }

  removerTeste(testId: string): void {
    if (!this.currentFormula || !this.currentVersion) return;
    if (this.apiOnline) {
      this.formulaService.deleteTest(this.currentFormula.code, this.currentVersion.version, testId).subscribe({
        next: () => this.carregarTestes()
      });
    } else {
      this.testCases = this.testCases.filter(t => t.id !== testId);
    }
  }

  // Simulador
  inicializarSimulador(): void {
    this.simInputs = {};
    for (const k of this.getSchemaKeys()) {
      this.simInputs[k] = 7.0;
    }
    this.simResult = null;
    this.simResultMeta = 'Aguardando simulação';
  }

  simularCalculo(): void {
    if (!this.currentFormula || !this.currentVersion) return;
    if (this.apiOnline) {
      this.formulaService.simulate(this.currentFormula.code, this.currentVersion.version, this.simInputs).subscribe({
        next: (res) => {
          this.simResult = res.result;
          this.simResultMeta = `Versão v${this.currentVersion!.version} | Backend Spring Boot (BigDecimal) | Precisão ${this.roundPrecision}`;
        },
        error: (err) => alert('Erro na simulação: ' + (err.error?.error || err.message))
      });
    } else {
      alert('Inicie o servidor Spring Boot na porta 8080 para simulação determinística oficial.');
    }
  }

  // Histórico
  atualizarDslSpec(v: FormulaVersion): void {
    this.selectedHistoryVersion = v;
    const inputsLines = Object.entries(v.inputsSchema || {}).map(([k, d]) => {
      const nome = d.nome || d.name || k;
      const tipo = d.tipo || d.type || 'DECIMAL';
      const min = d.min !== undefined ? d.min : 0;
      const max = d.max !== undefined ? d.max : 10;
      const req = d.obrigatorio !== undefined ? d.obrigatorio : (d.required !== undefined ? d.required : true);
      const desc = d.descricao || d.description || '';
      return `    ${nome}: ${tipo} [min=${min}, max=${max}, required=${req}] // ${desc}`;
    }).join('\n');

    this.historyDslSpec = `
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
  }

  // Receitas do Guia
  carregarReceita(expr: string): void {
    this.expression = expr;
    this.activeTab = 'studio';
    this.validarExpressaoEmTempoReal();
    alert('Expressão carregada no Editor DSL!');
  }

  // Submissão de Modais
  submeterNovaFormula(): void {
    if (!this.novoFormulaCode || !this.novoFormulaName) return;
    const nova: Formula = {
      code: this.novoFormulaCode.trim(),
      name: this.novoFormulaName.trim(),
      category: this.novoFormulaCat.trim(),
      description: this.novoFormulaDesc.trim()
    };
    if (this.apiOnline) {
      this.formulaService.createFormula(nova).subscribe({
        next: () => {
          this.modalNovaFormula = false;
          this.carregarFormulas();
        }
      });
    } else {
      this.formulas.push(nova);
      this.modalNovaFormula = false;
      this.selecionarFormula(nova.code);
    }
  }

  submeterNovaVersao(): void {
    if (!this.novoVersaoNum || !this.currentFormula) return;
    const vNum = this.novoVersaoNum.trim();
    if (this.apiOnline) {
      const payload = {
        version: vNum,
        expression: this.expression,
        inputs_schema: this.currentVersion?.inputsSchema || {},
        rounding_policy: { precision: Number(this.roundPrecision), mode: this.roundMode }
      };
      this.formulaService.createVersion(this.currentFormula.code, payload).subscribe({
        next: () => {
          this.modalNovaVersao = false;
          this.carregarVersoes(this.currentFormula!.code);
        }
      });
    } else {
      this.versions.push({
        id: 'v_' + vNum,
        formulaCode: this.currentFormula.code,
        version: vNum,
        expression: this.expression,
        inputsSchema: this.currentVersion?.inputsSchema || {},
        roundingPolicy: { precision: Number(this.roundPrecision), mode: this.roundMode },
        status: 'DRAFT',
        createdAt: new Date().toISOString()
      });
      this.modalNovaVersao = false;
      this.selecionarVersao(vNum);
    }
  }

  abrirModalNovoInput(): void {
    this.novoInputNome = '';
    this.novoInputMin = 0.0;
    this.novoInputMax = 10.0;
    this.novoInputReq = true;
    this.novoInputDesc = '';
    this.modalNovoInput = true;
  }

  submeterNovoInput(): void {
    if (!this.novoInputNome || !this.currentVersion) return;
    if (!this.currentVersion.inputsSchema) this.currentVersion.inputsSchema = {};
    const nome = this.novoInputNome.trim();
    this.currentVersion.inputsSchema[nome] = {
      nome: nome,
      tipo: 'DECIMAL',
      min: Number(this.novoInputMin),
      max: Number(this.novoInputMax),
      obrigatorio: this.novoInputReq,
      descricao: this.novoInputDesc.trim()
    };
    this.modalNovoInput = false;
    this.validarExpressaoEmTempoReal();
    this.inicializarSimulador();
  }

  abrirModalNovoTeste(): void {
    this.novoTesteDesc = '';
    this.novoTesteInputs = {};
    for (const k of this.getSchemaKeys()) {
      this.novoTesteInputs[k] = 7.0;
    }
    this.novoTesteExp = 7.5;
    this.modalNovoTeste = true;
  }

  submeterNovoTeste(): void {
    if (!this.novoTesteDesc || !this.currentFormula || !this.currentVersion) return;
    const payload = {
      description: this.novoTesteDesc.trim(),
      inputs: this.novoTesteInputs,
      expected_output: Number(this.novoTesteExp)
    };

    if (this.apiOnline) {
      this.formulaService.addTest(this.currentFormula.code, this.currentVersion.version, payload).subscribe({
        next: () => {
          this.modalNovoTeste = false;
          this.carregarTestes();
        }
      });
    } else {
      this.testCases.push({
        id: 't_' + Date.now(),
        description: payload.description,
        inputs: payload.inputs,
        expectedOutput: payload.expected_output
      });
      this.modalNovoTeste = false;
    }
  }
}
