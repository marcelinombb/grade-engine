import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, catchError, of } from 'rxjs';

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
  expectedOutput: number;
}

export interface ItemRelatorioTeste {
  testCaseId: string;
  descricao: string;
  passou: boolean;
  saidaEsperada: number;
  saidaObtida: number;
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

@Injectable({
  providedIn: 'root'
})
export class FormulaService {
  private http = inject(HttpClient);
  public apiUrl = 'http://localhost:8080/api/v1/formulas';

  checkConnection(): Observable<boolean> {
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
    return this.http.post<RelatorioTestes>(`${this.apiUrl}/${code}/versions/${version}/run-tests`, {});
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
  ): Observable<{ result: number }> {
    const payload: any = { inputs };
    if (expression) payload.expression = expression;
    if (roundingPolicy) payload.rounding_policy = roundingPolicy;
    return this.http.post<{ result: number }>(`${this.apiUrl}/${code}/versions/${version}/simulate`, payload);
  }
}
