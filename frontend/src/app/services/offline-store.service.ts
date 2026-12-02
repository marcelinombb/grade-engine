import { Injectable } from '@angular/core';
import { Formula, FormulaTestCase, FormulaVersion } from './formula.service';

export interface OfflineStore {
  formulas: Formula[];
  versions: Record<string, FormulaVersion[]>;
  tests: Record<string, FormulaTestCase[]>;
}

@Injectable({
  providedIn: 'root'
})
export class OfflineStoreService {
  private readonly STORAGE_KEY = 'grade_engine_studio_data_v1';
  private cache: OfflineStore | null = null;

  obterStore(): OfflineStore {
    if (this.cache) return this.cache;
    try {
      const raw = localStorage.getItem(this.STORAGE_KEY);
      if (raw) {
        const parsed = JSON.parse(raw) as OfflineStore;
        if (parsed && Array.isArray(parsed.formulas) && parsed.formulas.length > 0) {
          this.cache = parsed;
          return parsed;
        }
      }
    } catch {
      // ignora armazenamento corrompido
    }
    this.cache = this.criarStoreDemoInicial();
    this.persistir();
    return this.cache;
  }

  persistir(): void {
    if (!this.cache) return;
    try {
      localStorage.setItem(this.STORAGE_KEY, JSON.stringify(this.cache));
    } catch {
      // ignora erros de quota
    }
  }

  restaurarDemo(): OfflineStore {
    try {
      localStorage.removeItem(this.STORAGE_KEY);
    } catch {
      // ignora
    }
    this.cache = this.criarStoreDemoInicial();
    this.persistir();
    return this.cache;
  }

  adicionarFormula(nova: Formula): Formula[] {
    const store = this.obterStore();
    store.formulas = [...store.formulas, nova];
    this.persistir();
    return [...store.formulas];
  }

  garantirVersoes(code: string): FormulaVersion[] {
    const store = this.obterStore();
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
      this.persistir();
    }
    return [...store.versions[code]];
  }

  sincronizarVersao(formulaCode: string, versaoAtualizada: FormulaVersion): void {
    const store = this.obterStore();
    const list = store.versions[formulaCode] || [];
    const idx = list.findIndex(item => item.version === versaoAtualizada.version);
    if (idx >= 0) {
      list[idx] = versaoAtualizada;
    } else {
      list.push(versaoAtualizada);
    }
    store.versions[formulaCode] = [...list];
    this.persistir();
  }

  listarTestes(code: string, version: string): FormulaTestCase[] {
    const store = this.obterStore();
    return [...(store.tests[`${code}::${version}`] || [])];
  }

  salvarTestes(code: string, version: string, testes: FormulaTestCase[]): void {
    const store = this.obterStore();
    store.tests[`${code}::${version}`] = [...testes];
    this.persistir();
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
            expression: 'SE(MEDIA(N1, N2) >= 6, MEDIA(N1, N2), MEDIA(MEDIA(N1, N2), SE_VAZIO(REC, 0)))',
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
}
