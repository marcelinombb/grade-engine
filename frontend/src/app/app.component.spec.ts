import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { AppComponent } from './app.component';
import { ToastService } from './services/toast.service';
import { OfflineStoreService } from './services/offline-store.service';
import { GovernanceService } from './services/governance.service';
import { FormulaVisualMapperService } from './services/formula-visual-mapper.service';
import { AstNode } from './models/visual-formula.model';

describe('AppComponent', () => {
  beforeEach(async () => {
    localStorage.clear();
    await TestBed.configureTestingModule({
      imports: [AppComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()]
    }).compileComponents();
  });

  it('deve criar o Formula Studio', () => {
    const fixture = TestBed.createComponent(AppComponent);
    expect(fixture.componentInstance).toBeTruthy();
  });

  it('deve iniciar na aba Studio', () => {
    const fixture = TestBed.createComponent(AppComponent);
    expect(fixture.componentInstance.activeTab()).toBe('studio');
  });
});

describe('ToastService', () => {
  it('deve adicionar e fechar notificações', () => {
    const service = new ToastService();
    service.mostrar('Olá', 'success');
    expect(service.toasts().length).toBe(1);
    service.fechar(service.toasts()[0].id);
    expect(service.toasts().length).toBe(0);
  });
});

describe('OfflineStoreService', () => {
  beforeEach(() => localStorage.clear());

  it('deve semear dados de demonstração e persistir testes por versão', () => {
    const store = new OfflineStoreService();
    expect(store.obterStore().formulas.length).toBeGreaterThan(0);

    store.salvarTestes('X', '1.0', [{ id: 'a', description: 'caso', inputs: { N1: 5 }, expectedOutput: 5 }]);
    expect(new OfflineStoreService().listarTestes('X', '1.0').length).toBe(1);
  });
});

describe('GovernanceService', () => {
  it('deve gerar especificação formal com política e expressão', () => {
    const spec = new GovernanceService().gerarEspecificacaoFormal({
      id: '1',
      formulaCode: 'F',
      version: '1.0',
      expression: 'MEDIA(N1, N2)',
      inputsSchema: { N1: { nome: 'N1', min: 0, max: 10 } },
      roundingPolicy: { precision: 1, mode: 'HALF_UP' },
      status: 'DRAFT'
    });
    expect(spec).toContain('resultado = MEDIA(N1, N2)');
    expect(spec).toContain('mode: HALF_UP');
  });

  it('deve comparar versões no Shadow Run com avaliador injetado', () => {
    const avaliador = (formula: string, inputs: Record<string, number>) =>
      ({ ok: true, resultado: formula === 'BASE' ? inputs['N1'] : inputs['N1'] + 1 });
    const rel = new GovernanceService().executarShadowRun(
      avaliador, { N1: { min: 0, max: 10 } },
      'BASE', { precision: 1, mode: 'HALF_UP' },
      'CAND', { precision: 1, mode: 'HALF_UP' }, 6
    );
    expect(rel.total).toBe(10);
    expect(rel.subiram).toBe(10);
  });
});

describe('FormulaVisualMapperService', () => {
  const mapper = new FormulaVisualMapperService();

  it('deve converter fórmula simples em uma linha sem RETORNAR', () => {
    const ast: AstNode = {
      tipo: 'Funcao',
      nome: 'media',
      args: [{ tipo: 'Variavel', nome: 'N1' }, { tipo: 'Variavel', nome: 'N2' }]
    };
    const doc = mapper.astParaVisual('MEDIA(N1, N2)', ast);
    expect(mapper.visualParaDsl(doc)).toBe('MEDIA(N1, N2)');
  });

  it('deve preservar porcentagem literal e comentário de cabeçalho', () => {
    const ast: AstNode = {
      tipo: 'Soma',
      esquerda: { tipo: 'Multiplicacao', esquerda: { tipo: 'Variavel', nome: 'P1' }, direita: { tipo: 'Numero', valor: 0.3, porcentagem: true } },
      direita: { tipo: 'Multiplicacao', esquerda: { tipo: 'Variavel', nome: 'P2' }, direita: { tipo: 'Numero', valor: 0.7, porcentagem: true } }
    };
    const doc = mapper.astParaVisual('// Portaria 14/2026\nP1 * 30% + P2 * 70%', ast);
    expect(doc.comentarioCabecalho).toBe('Portaria 14/2026');
    expect(mapper.visualParaDsl(doc)).toBe('// Portaria 14/2026\nP1 * 30% + P2 * 70%');
  });

  it('deve preservar precedência aritmética com parênteses', () => {
    const ast: AstNode = {
      tipo: 'Multiplicacao',
      esquerda: { tipo: 'Soma', esquerda: { tipo: 'Variavel', nome: 'P1' }, direita: { tipo: 'Variavel', nome: 'P2' } },
      direita: { tipo: 'Numero', valor: 3 }
    };
    const doc = mapper.astParaVisual('(P1 + P2) * 3', ast);
    expect(mapper.visualParaDsl(doc)).toBe('(P1 + P2) * 3');

    const astSub: AstNode = {
      tipo: 'Subtracao',
      esquerda: { tipo: 'Numero', valor: 10 },
      direita: { tipo: 'Subtracao', esquerda: { tipo: 'Variavel', nome: 'P1' }, direita: { tipo: 'Variavel', nome: 'P2' } }
    };
    expect(mapper.visualParaDsl(mapper.astParaVisual('10 - (P1 - P2)', astSub))).toBe('10 - (P1 - P2)');
  });

  it('deve fazer fallback para expressaoLivre em condição booleana mista (A OU B) E C', () => {
    const ast: AstNode = {
      tipo: 'Funcao',
      nome: 'se',
      args: [
        {
          tipo: 'LogicoE',
          esquerda: {
            tipo: 'LogicoOu',
            esquerda: { tipo: 'MaiorIgual', esquerda: { tipo: 'Variavel', nome: 'A' }, direita: { tipo: 'Numero', valor: 5 } },
            direita: { tipo: 'MaiorIgual', esquerda: { tipo: 'Variavel', nome: 'B' }, direita: { tipo: 'Numero', valor: 5 } }
          },
          direita: { tipo: 'MaiorIgual', esquerda: { tipo: 'Variavel', nome: 'C' }, direita: { tipo: 'Numero', valor: 75 } }
        },
        { tipo: 'Numero', valor: 10 },
        { tipo: 'Numero', valor: 0 }
      ]
    };
    const doc = mapper.astParaVisual('', ast);
    expect(doc.blocoRaiz.saida.kind).toBe('decisao');
    if (doc.blocoRaiz.saida.kind === 'decisao') {
      expect(doc.blocoRaiz.saida.casos[0].condicao.expressaoLivre).toBe('A >= 5 OU B >= 5 E C >= 75');
    }
  });

  it('deve anotar caminhos exatos para DEFINIR, SE, SENAO SE e SENAO', () => {
    const ast: AstNode = {
      tipo: 'Bloco',
      declaracoes: [{ nome: 'm', valor: { tipo: 'Variavel', nome: 'N1' } }],
      resultado: {
        tipo: 'Funcao',
        nome: 'se',
        args: [
          { tipo: 'Menor', esquerda: { tipo: 'Variavel', nome: 'FREQ' }, direita: { tipo: 'Numero', valor: 75 } },
          { tipo: 'Numero', valor: 0 },
          {
            tipo: 'Funcao',
            nome: 'se',
            args: [
              { tipo: 'MaiorIgual', esquerda: { tipo: 'Variavel', nome: 'm' }, direita: { tipo: 'Numero', valor: 7 } },
              { tipo: 'Variavel', nome: 'm' },
              { tipo: 'Numero', valor: 4 }
            ]
          }
        ]
      }
    };
    const doc = mapper.astParaVisual('', ast);
    expect(doc.blocoRaiz.definicoes[0].astPath).toBe('root.def[0]');
    if (doc.blocoRaiz.saida.kind === 'decisao') {
      expect(doc.blocoRaiz.saida.casos[0].sePath).toBe('root.res');
      expect(doc.blocoRaiz.saida.casos[0].branchPath).toBe('root.res.t');
      expect(doc.blocoRaiz.saida.casos[1].sePath).toBe('root.res.f');
      expect(doc.blocoRaiz.saida.casos[1].branchPath).toBe('root.res.f.t');
      expect(doc.blocoRaiz.saida.elsePath).toBe('root.res.f.f');
    }
    const dsl = mapper.visualParaDsl(doc);
    expect(dsl).toContain('DEFINIR m = N1');
    expect(dsl).toContain('SENAO SE m >= 7 ENTAO');
    expect(dsl).toContain('RETORNAR m');
  });
});
