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
          this.cache = this.mesclarExemplosFaltantes(parsed);
          return this.cache;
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

  private mesclarExemplosFaltantes(atual: OfflineStore): OfflineStore {
    const demo = this.criarStoreDemoInicial();
    const existentes = new Set(atual.formulas.map(f => f.code));
    let mudou = false;

    for (const f of demo.formulas) {
      if (!existentes.has(f.code)) {
        atual.formulas.push(f);
        if (demo.versions[f.code]) {
          atual.versions[f.code] = demo.versions[f.code];
        }
        const key = `${f.code}::1.0`;
        if (demo.tests[key]) {
          atual.tests[key] = demo.tests[key];
        }
        mudou = true;
      }
    }

    if (mudou) {
      this.cache = atual;
      this.persistir();
    }
    return atual;
  }

  private criarStoreDemoInicial(): OfflineStore {
    const now = new Date().toISOString();
    const inp = (nome: string, max: number, obrigatorio: boolean, descricao: string) => ({
      nome,
      tipo: 'DECIMAL',
      min: 0,
      max,
      obrigatorio,
      descricao
    });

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
        },
        {
          code: 'MEDIA_BIMESTRAL',
          name: 'Média Bimestral Simples (4 Bimestres)',
          description: 'Média aritmética clássica dos 4 bimestres do ano letivo (padrão LDB em redes estaduais e municipais).',
          category: 'EDUCACAO_BASICA'
        },
        {
          code: 'MEDIA_TRIMESTRAL_PESOS',
          name: 'Média Trimestral Ponderada (Pesos 1, 2, 3)',
          description: 'Ponderação crescente por trimestre (T1 peso 1, T2 peso 2, T3 peso 3), comum em colégios particulares, IFs e ETECs.',
          category: 'EDUCACAO_BASICA'
        },
        {
          code: 'SOMA_PONTOS_ANUAL',
          name: 'Soma Acumulada Anual (0 a 100 pontos)',
          description: 'Somatório de pontos distribuídos nos 4 bimestres com teto de 100 pontos (comum em redes estaduais como MG e PR).',
          category: 'EDUCACAO_BASICA'
        },
        {
          code: 'RECUPERACAO_PARALELA_ETAPAS',
          name: 'Recuperação Paralela Substitutiva por Etapa',
          description: 'Em cada semestre prevalece a maior nota entre a avaliação regular e a recuperação paralela (nunca prejudica o aluno).',
          category: 'EDUCACAO_BASICA'
        },
        {
          code: 'RECUPERACAO_COM_TETO',
          name: 'Recuperação com Teto Máximo (6,0)',
          description: 'Aluno que vai para recuperação pode atingir no máximo 6,0 na nota de recuperação, preservando sua média se for maior.',
          category: 'EDUCACAO_BASICA'
        },
        {
          code: 'FECHAMENTO_EXAME_60_40',
          name: 'Fechamento com Exame Final (60/40)',
          description: 'Média >= 7 aprova direto; entre 4 e 6,9 faz exame ponderado (60% média + 40% exame) sem nunca piorar; < 4 reprova.',
          category: 'ENSINO_SUPERIOR'
        },
        {
          code: 'PROVA_SUBSTITUTIVA_3_MAIORES',
          name: 'Prova Substitutiva (3 Maiores de 4)',
          description: 'Calcula a média das 3 maiores notas entre P1, P2, P3 e SUB (substitui automaticamente a menor se SUB for maior).',
          category: 'ENSINO_SUPERIOR'
        },
        {
          code: 'SITUACAO_SEMESTRAL',
          name: 'Situação Semestral (Nota e Frequência)',
          description: 'Decide a situação oficial do aluno sem distorcer a nota numérica (REPROVADO_FALTA, APROVADO, EXAME ou REPROVADO_NOTA).',
          category: 'EDUCACAO_BASICA'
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
              N1: inp('N1', 10, true, 'Nota do 1º Semestre'),
              N2: inp('N2', 10, true, 'Nota do 2º Semestre'),
              REC: inp('REC', 10, false, 'Prova de Recuperação Semestral')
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
              P1: inp('P1', 10, true, 'Prova 1 (Peso 2)'),
              P2: inp('P2', 10, true, 'Prova 2 (Peso 3)'),
              TRAB: inp('TRAB', 10, true, 'Trabalhos Práticos (Peso 1)')
            },
            roundingPolicy: { precision: 2, mode: 'HALF_UP' },
            status: 'DRAFT',
            createdAt: now
          }
        ],
        MEDIA_BIMESTRAL: [
          {
            id: 'demo_v1_media_bimestral',
            formulaCode: 'MEDIA_BIMESTRAL',
            version: '1.0',
            expression: 'MEDIA(B1, B2, B3, B4)',
            inputsSchema: {
              B1: inp('B1', 10, true, '1º Bimestre'),
              B2: inp('B2', 10, true, '2º Bimestre'),
              B3: inp('B3', 10, true, '3º Bimestre'),
              B4: inp('B4', 10, true, '4º Bimestre')
            },
            roundingPolicy: { precision: 1, mode: 'HALF_UP' },
            status: 'DRAFT',
            createdAt: now
          }
        ],
        MEDIA_TRIMESTRAL_PESOS: [
          {
            id: 'demo_v1_media_trimestral',
            formulaCode: 'MEDIA_TRIMESTRAL_PESOS',
            version: '1.0',
            expression: 'MEDIA_PONDERADA(T1, 1, T2, 2, T3, 3)',
            inputsSchema: {
              T1: inp('T1', 10, true, '1º Trimestre (Peso 1)'),
              T2: inp('T2', 10, true, '2º Trimestre (Peso 2)'),
              T3: inp('T3', 10, true, '3º Trimestre (Peso 3)')
            },
            roundingPolicy: { precision: 1, mode: 'HALF_UP' },
            status: 'DRAFT',
            createdAt: now
          }
        ],
        SOMA_PONTOS_ANUAL: [
          {
            id: 'demo_v1_soma_pontos',
            formulaCode: 'SOMA_PONTOS_ANUAL',
            version: '1.0',
            expression: 'LIMITAR(SOMA(B1, B2, B3, B4), 0, 100)',
            inputsSchema: {
              B1: inp('B1', 30, true, 'Pontos do 1º Bimestre'),
              B2: inp('B2', 30, true, 'Pontos do 2º Bimestre'),
              B3: inp('B3', 30, true, 'Pontos do 3º Bimestre'),
              B4: inp('B4', 30, true, 'Pontos do 4º Bimestre')
            },
            roundingPolicy: { precision: 1, mode: 'HALF_UP' },
            status: 'DRAFT',
            createdAt: now
          }
        ],
        RECUPERACAO_PARALELA_ETAPAS: [
          {
            id: 'demo_v1_rec_paralela',
            formulaCode: 'RECUPERACAO_PARALELA_ETAPAS',
            version: '1.0',
            expression:
              '// Em cada semestre prevalece a maior nota entre a regular e a recuperação paralela\n' +
              'DEFINIR s1 = MAIOR(N1, SE_VAZIO(REC1, 0))\n' +
              'DEFINIR s2 = MAIOR(N2, SE_VAZIO(REC2, 0))\n' +
              'RETORNAR MEDIA(s1, s2)',
            inputsSchema: {
              N1: inp('N1', 10, true, 'Nota Regular 1º Semestre'),
              REC1: inp('REC1', 10, false, 'Recuperação Paralela 1º Semestre'),
              N2: inp('N2', 10, true, 'Nota Regular 2º Semestre'),
              REC2: inp('REC2', 10, false, 'Recuperação Paralela 2º Semestre')
            },
            roundingPolicy: { precision: 1, mode: 'HALF_UP' },
            status: 'DRAFT',
            createdAt: now
          }
        ],
        RECUPERACAO_COM_TETO: [
          {
            id: 'demo_v1_rec_teto',
            formulaCode: 'RECUPERACAO_COM_TETO',
            version: '1.0',
            expression:
              '// Recuperação com teto máximo 6,0 (nunca reduz a média original)\n' +
              'DEFINIR media = MEDIA(N1, N2)\n' +
              'SE media >= 6 ENTAO\n' +
              '  RETORNAR media\n' +
              'SENAO\n' +
              '  RETORNAR MAIOR(media, MENOR(SE_VAZIO(REC, 0), 6))\n' +
              'FIM',
            inputsSchema: {
              N1: inp('N1', 10, true, 'Nota 1'),
              N2: inp('N2', 10, true, 'Nota 2'),
              REC: inp('REC', 10, false, 'Prova de Recuperação (teto 6,0)')
            },
            roundingPolicy: { precision: 1, mode: 'HALF_UP' },
            status: 'DRAFT',
            createdAt: now
          }
        ],
        FECHAMENTO_EXAME_60_40: [
          {
            id: 'demo_v1_exame_60_40',
            formulaCode: 'FECHAMENTO_EXAME_60_40',
            version: '1.0',
            expression:
              '// Aprovado >= 7 | Exame 60/40 entre 4 e 6,9 | Reprovado < 4\n' +
              'DEFINIR media = MEDIA_PONDERADA(P1, 2, P2, 3, TRAB, 1)\n' +
              'SE media >= 7 ENTAO\n' +
              '  RETORNAR media\n' +
              'SENAO SE media >= 4 ENTAO\n' +
              '  DEFINIR pos_exame = MEDIA_PONDERADA(media, 6, SE_VAZIO(EXAME, 0), 4)\n' +
              '  RETORNAR MAIOR(media, pos_exame)\n' +
              'SENAO\n' +
              '  RETORNAR media\n' +
              'FIM',
            inputsSchema: {
              P1: inp('P1', 10, true, 'Prova 1 (Peso 2)'),
              P2: inp('P2', 10, true, 'Prova 2 (Peso 3)'),
              TRAB: inp('TRAB', 10, true, 'Trabalhos (Peso 1)'),
              EXAME: inp('EXAME', 10, false, 'Exame Final (Peso 40%)')
            },
            roundingPolicy: { precision: 1, mode: 'HALF_UP' },
            status: 'DRAFT',
            createdAt: now
          }
        ],
        PROVA_SUBSTITUTIVA_3_MAIORES: [
          {
            id: 'demo_v1_sub_3_maiores',
            formulaCode: 'PROVA_SUBSTITUTIVA_3_MAIORES',
            version: '1.0',
            expression:
              '// SUB substitui automaticamente a menor entre P1, P2 e P3 se for maior\n' +
              'MEDIA_MAIORES(3, P1, P2, P3, SE_VAZIO(SUB, 0))',
            inputsSchema: {
              P1: inp('P1', 10, true, 'Prova 1'),
              P2: inp('P2', 10, true, 'Prova 2'),
              P3: inp('P3', 10, true, 'Prova 3'),
              SUB: inp('SUB', 10, false, 'Prova Substitutiva (opcional)')
            },
            roundingPolicy: { precision: 1, mode: 'HALF_UP' },
            status: 'DRAFT',
            createdAt: now
          }
        ],
        SITUACAO_SEMESTRAL: [
          {
            id: 'demo_v1_situacao_semestral',
            formulaCode: 'SITUACAO_SEMESTRAL',
            version: '1.0',
            expression:
              '// Regra oficial de situação semestral (Frequência mínima 75%)\n' +
              'DEFINIR media = MEDIA(N1, N2)\n' +
              'SE FREQ < 75 ENTAO\n' +
              '  RETORNAR "REPROVADO_FALTA"\n' +
              'SENAO SE media >= 7 ENTAO\n' +
              '  RETORNAR "APROVADO"\n' +
              'SENAO SE media >= 4 ENTAO\n' +
              '  RETORNAR "EXAME"\n' +
              'SENAO\n' +
              '  RETORNAR "REPROVADO_NOTA"\n' +
              'FIM',
            inputsSchema: {
              N1: inp('N1', 10, true, 'Nota do 1º Semestre'),
              N2: inp('N2', 10, true, 'Nota do 2º Semestre'),
              FREQ: inp('FREQ', 100, true, 'Frequência (%)')
            },
            roundingPolicy: { precision: 1, mode: 'HALF_UP' },
            outputType: 'CATEGORICAL',
            allowedOutputs: ['APROVADO', 'EXAME', 'REPROVADO_NOTA', 'REPROVADO_FALTA'],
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
        ],
        'MEDIA_BIMESTRAL::1.0': [
          { id: 't6', description: 'Aprovado com notas regulares', inputs: { B1: 7.0, B2: 8.0, B3: 6.0, B4: 9.0 }, expectedOutput: 7.5 },
          { id: 't7', description: 'Média exata no corte 6,0', inputs: { B1: 6.0, B2: 6.0, B3: 5.0, B4: 7.0 }, expectedOutput: 6.0 }
        ],
        'MEDIA_TRIMESTRAL_PESOS::1.0': [
          { id: 't8', description: 'Evolução crescente ao longo do ano', inputs: { T1: 5.0, T2: 7.0, T3: 9.0 }, expectedOutput: 7.7 },
          { id: 't9', description: 'Notas uniformes', inputs: { T1: 6.0, T2: 6.0, T3: 6.0 }, expectedOutput: 6.0 }
        ],
        'SOMA_PONTOS_ANUAL::1.0': [
          { id: 't10', description: 'Pontuação anual dentro do limite', inputs: { B1: 18.0, B2: 20.0, B3: 22.0, B4: 25.0 }, expectedOutput: 85.0 },
          { id: 't11', description: 'Teto travado em 100 pontos', inputs: { B1: 28.0, B2: 28.0, B3: 28.0, B4: 28.0 }, expectedOutput: 100.0 }
        ],
        'RECUPERACAO_PARALELA_ETAPAS::1.0': [
          { id: 't12', description: 'REC1 substitui N1 menor', inputs: { N1: 4.0, N2: 8.0, REC1: 7.0 }, expectedOutput: 7.5 },
          { id: 't13', description: 'Recuperação menor não reduz a nota original', inputs: { N1: 7.0, N2: 8.0, REC1: 3.0, REC2: 5.0 }, expectedOutput: 7.5 }
        ],
        'RECUPERACAO_COM_TETO::1.0': [
          { id: 't14', description: 'Aprovado direto acima de 6,0', inputs: { N1: 7.0, N2: 8.0 }, expectedOutput: 7.5 },
          { id: 't15', description: 'Recuperação 9,5 limitada ao teto 6,0', inputs: { N1: 4.0, N2: 4.0, REC: 9.5 }, expectedOutput: 6.0 },
          { id: 't16', description: 'Recuperação inferior preserva a média anterior', inputs: { N1: 5.0, N2: 5.0, REC: 3.0 }, expectedOutput: 5.0 }
        ],
        'FECHAMENTO_EXAME_60_40::1.0': [
          { id: 't17', description: 'Aprovação direta sem exame', inputs: { P1: 8.0, P2: 8.0, TRAB: 8.0 }, expectedOutput: 8.0 },
          { id: 't18', description: 'Exame 60/40 eleva média 5,0 para 6,0', inputs: { P1: 5.0, P2: 5.0, TRAB: 5.0, EXAME: 7.5 }, expectedOutput: 6.0 },
          { id: 't19', description: 'Exame baixo não reduz média original', inputs: { P1: 5.0, P2: 5.0, TRAB: 5.0, EXAME: 2.0 }, expectedOutput: 5.0 },
          { id: 't20', description: 'Média abaixo de 4,0 sem direito a exame', inputs: { P1: 3.0, P2: 3.0, TRAB: 3.0, EXAME: 10.0 }, expectedOutput: 3.0 }
        ],
        'PROVA_SUBSTITUTIVA_3_MAIORES::1.0': [
          { id: 't21', description: 'SUB 9,0 descarta P2 = 3,0', inputs: { P1: 8.0, P2: 3.0, P3: 7.0, SUB: 9.0 }, expectedOutput: 8.0 },
          { id: 't22', description: 'Sem SUB informada considera apenas P1, P2 e P3', inputs: { P1: 7.0, P2: 8.0, P3: 9.0 }, expectedOutput: 8.0 },
          { id: 't23', description: 'SUB menor que todas as provas é descartada', inputs: { P1: 7.0, P2: 8.0, P3: 9.0, SUB: 4.0 }, expectedOutput: 8.0 }
        ],
        'SITUACAO_SEMESTRAL::1.0': [
          { id: 't24', description: 'Frequência insuficiente mesmo com média alta', inputs: { N1: 9.0, N2: 9.0, FREQ: 60.0 }, expectedText: 'REPROVADO_FALTA' },
          { id: 't25', description: 'Aprovado direto por média e frequência', inputs: { N1: 8.0, N2: 7.0, FREQ: 85.0 }, expectedText: 'APROVADO' },
          { id: 't26', description: 'Encaminhado para exame final', inputs: { N1: 5.0, N2: 5.0, FREQ: 80.0 }, expectedText: 'EXAME' },
          { id: 't27', description: 'Reprovado por nota insuficiente', inputs: { N1: 2.0, N2: 3.0, FREQ: 90.0 }, expectedText: 'REPROVADO_NOTA' }
        ]
      }
    };
  }
}
