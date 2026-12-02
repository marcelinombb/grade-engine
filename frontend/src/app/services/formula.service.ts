import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, map } from 'rxjs';

export interface Formula {
  code: string;
  name: string;
  description?: string;
  category?: string;
}

export interface DefinicaoInput {
  name?: string;
  nome?: string;
  type?: string;
  tipo?: string;
  min?: number;
  max?: number;
  required?: boolean;
  obrigatorio?: boolean;
  description?: string;
  descricao?: string;
}

export interface RoundingPolicy {
  precision: number;
  mode: string;
}

export interface FormulaVersion {
  id: string;
  formulaCode: string;
  version: string;
  expression: string;
  inputsSchema: Record<string, DefinicaoInput>;
  roundingPolicy: RoundingPolicy;
  outputType?: 'NUMERIC' | 'CATEGORICAL';
  allowedOutputs?: string[];
  status: 'DRAFT' | 'PUBLISHED' | 'ARCHIVED';
  createdAt?: string;
  publishedAt?: string;
  publishedBy?: string;
}

export interface FormulaTestCase {
  id: string;
  versionId?: string;
  description: string;
  inputs: Record<string, number>;
  expectedOutput?: number | null;
  expectedText?: string | null;
}

export interface ItemRelatorioTeste {
  testCaseId: string;
  descricao: string;
  passou: boolean;
  saidaEsperada?: number | null;
  saidaObtida?: number | null;
  esperadoTexto?: string | null;
  obtidoTexto?: string | null;
  mensagemErro?: string;
}

export interface RelatorioTestes {
  total: number;
  sucessos: number;
  falhas: number;
  todosPassaram: boolean;
  itens: ItemRelatorioTeste[];
  tempoExecucaoMs: number;
}

export interface PassoDeCalculo {
  expressao: string;
  resultado: string;
  tipo: string;
}

export interface SimulacaoResponse {
  result: number | null;
  resultType?: 'NUMERIC' | 'CATEGORICAL';
  resultText?: string | null;
  steps?: PassoDeCalculo[];
}

export interface ResultadoMeta {
  alcancavel: boolean;
  jaAtingida: boolean;
  notaNecessaria: number | null;
  notaComMinimo: number | null;
  notaComMaximo: number | null;
  mensagem: string;
}

@Injectable({
  providedIn: 'root'
})
export class FormulaService {
  private http = inject(HttpClient);
  private readonly STORAGE_KEY = 'grade_engine_api_url';
  public apiUrl = this.loadInitialApiUrl();

  private loadInitialApiUrl(): string {
    try {
      const saved = localStorage.getItem(this.STORAGE_KEY);
      if (saved && saved.trim()) {
        return this.normalizeUrl(saved);
      }
    } catch {
      // ignore storage errors
    }
    if (typeof window !== 'undefined') {
      const host = window.location.hostname;
      if (host.endsWith('github.io')) {
        return '';
      }
      if (host === 'localhost' || host === '127.0.0.1') {
        return 'http://localhost:8080/api/v1/formulas';
      }
      return '/api/v1/formulas';
    }
    return '';
  }

  public normalizeUrl(raw: string): string {
    const trimmed = (raw || '').trim().replace(/\/+$/, '');
    if (!trimmed) return '';
    if (trimmed.endsWith('/api/v1/formulas')) return trimmed;
    if (trimmed.endsWith('/api/v1')) return `${trimmed}/formulas`;
    return `${trimmed}/api/v1/formulas`;
  }

  public setApiUrl(raw: string): string {
    const normalized = this.normalizeUrl(raw);
    this.apiUrl = normalized;
    try {
      if (normalized) {
        localStorage.setItem(this.STORAGE_KEY, normalized);
      } else {
        localStorage.removeItem(this.STORAGE_KEY);
      }
    } catch {
      // ignore
    }
    return normalized;
  }

  checkConnection(): Observable<boolean> {
    if (!this.apiUrl) {
      return new Observable(obs => {
        obs.next(false);
        obs.complete();
      });
    }
    return new Observable(obs => {
      this.http.get<Formula[]>(this.apiUrl).subscribe({
        next: () => { obs.next(true); obs.complete(); },
        error: () => { obs.next(false); obs.complete(); }
      });
    });
  }

  getFormulas(): Observable<Formula[]> {
    return this.http.get<Formula[]>(this.apiUrl);
  }

  createFormula(formula: Formula): Observable<Formula> {
    return this.http.post<Formula>(this.apiUrl, formula);
  }

  getVersions(code: string): Observable<FormulaVersion[]> {
    return this.http.get<FormulaVersion[]>(`${this.apiUrl}/${code}/versions`);
  }

  createVersion(code: string, data: any): Observable<FormulaVersion> {
    return this.http.post<FormulaVersion>(`${this.apiUrl}/${code}/versions`, data);
  }

  updateVersion(code: string, version: string, data: any): Observable<FormulaVersion> {
    return this.http.put<FormulaVersion>(`${this.apiUrl}/${code}/versions/${version}`, data);
  }

  getTests(code: string, version: string): Observable<FormulaTestCase[]> {
    return this.http.get<FormulaTestCase[]>(`${this.apiUrl}/${code}/versions/${version}/tests`);
  }

  addTest(code: string, version: string, test: any): Observable<FormulaTestCase> {
    return this.http.post<FormulaTestCase>(`${this.apiUrl}/${code}/versions/${version}/tests`, test);
  }

  deleteTest(code: string, version: string, testId: string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${code}/versions/${version}/tests/${testId}`);
  }

  runTests(code: string, version: string): Observable<RelatorioTestes> {
    return this.http.post<any>(`${this.apiUrl}/${code}/versions/${version}/run-tests`, {}).pipe(
      map((res) => ({
        total: res.total ?? 0,
        sucessos: res.sucessos ?? res.passou ?? 0,
        falhas: res.falhas ?? res.falhou ?? 0,
        todosPassaram: Boolean(res.todosPassaram),
        tempoExecucaoMs: res.tempoExecucaoMs ?? 0,
        itens: (res.itens || []).map((item: any) => ({
          testCaseId: item.testCaseId ?? item.testId ?? '',
          descricao: item.descricao ?? '',
          passou: Boolean(item.passou),
          saidaEsperada: item.saidaEsperada ?? item.esperado ?? null,
          saidaObtida: item.saidaObtida ?? item.obtido ?? null,
          esperadoTexto: item.esperadoTexto ?? null,
          obtidoTexto: item.obtidoTexto ?? null,
          mensagemErro: item.mensagemErro ?? undefined
        }))
      }))
    );
  }

  publishVersion(code: string, version: string, publishedBy: string = 'coordenacao_angular'): Observable<FormulaVersion> {
    return this.http.post<FormulaVersion>(`${this.apiUrl}/${code}/versions/${version}/publish`, { published_by: publishedBy });
  }

  simulate(
    code: string,
    version: string,
    inputs: Record<string, number>,
    expression?: string,
    roundingPolicy?: RoundingPolicy
  ): Observable<SimulacaoResponse> {
    const payload: any = { inputs };
    if (expression) payload.expression = expression;
    if (roundingPolicy) payload.rounding_policy = roundingPolicy;
    return this.http.post<SimulacaoResponse>(`${this.apiUrl}/${code}/versions/${version}/simulate`, payload);
  }

  calculateTarget(
    code: string,
    version: string,
    inputs: Record<string, number>,
    targetVariable: string,
    targetGrade: number,
    min?: number,
    max?: number,
    expression?: string,
    roundingPolicy?: RoundingPolicy
  ): Observable<ResultadoMeta> {
    const payload: any = {
      inputs,
      target_variable: targetVariable,
      target_grade: targetGrade
    };
    if (min !== undefined) payload.min = min;
    if (max !== undefined) payload.max = max;
    if (expression) payload.expression = expression;
    if (roundingPolicy) payload.rounding_policy = roundingPolicy;
    return this.http.post<ResultadoMeta>(`${this.apiUrl}/${code}/versions/${version}/target`, payload);
  }
}
