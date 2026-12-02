import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { AppComponent } from './app.component';
import { ToastService } from './services/toast.service';
import { OfflineStoreService } from './services/offline-store.service';
import { GovernanceService } from './services/governance.service';
import { astParaEstadoBlockly, astParaEstadoBlocklyComAvisos, extrairComentarioCabecalho } from './blockly/ast-to-blockly';
import { gerarDslDoWorkspace } from './blockly/dsl-code-generator';
import {
  atualizarChecksRetornarPorRaiz,
  configurarTipoSaidaWorkspace,
  definirConfigWorkspace,
  detectarTipoSaidaDoWorkspace,
  registrarBlocosGradeEngine
} from './blockly/grade-engine-blocks';
import { AstNode } from './models/visual-formula.model';
import * as Blockly from 'blockly';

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

describe('Blockly AST Mapper', () => {
  it('deve extrair comentários iniciais // para Nota / Portaria', () => {
    const coment = extrairComentarioCabecalho('// Portaria 14/2026\n// Curso de Engenharia\nMEDIA(N1, N2)');
    expect(coment).toBe('Portaria 14/2026\nCurso de Engenharia');
  });

  it('deve gerar estado Blockly com chapéu ge_formula_root, DEFINIR e SE/SENAO SE', () => {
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
    const estado = astParaEstadoBlockly(ast) as {
      blocks: { blocks: Array<{ type: string; next?: { block: { type: string; next?: { block: { type: string; extraState?: { elseIfCount: number } } } } } }> };
    };
    const root = estado.blocks.blocks[0];
    expect(root.type).toBe('ge_formula_root');
    expect(root.next?.block.type).toBe('ge_definir');
    expect(root.next?.block.next?.block.type).toBe('ge_se_senao');
    expect(root.next?.block.next?.block.extraState?.elseIfCount).toBe(1);
  });

  it('deve fazer round-trip de literal textual com escape AST -> Blockly -> DSL', () => {
    registrarBlocosGradeEngine();
    const ast: AstNode = {
      tipo: 'Funcao',
      nome: 'se',
      args: [
        { tipo: 'Menor', esquerda: { tipo: 'Variavel', nome: 'FREQ' }, direita: { tipo: 'Numero', valor: 75 } },
        { tipo: 'Texto', valor: 'REPROVADO_FALTA' },
        { tipo: 'Texto', valor: 'STATUS "OK" \\ FIM' }
      ]
    };
    const { state, warnings } = astParaEstadoBlocklyComAvisos(ast, []);
    expect(warnings.length).toBe(0);

    const ws = new Blockly.Workspace();
    Blockly.serialization.workspaces.load(state, ws);
    configurarTipoSaidaWorkspace(ws, 'CATEGORICAL', []);
    const dsl = gerarDslDoWorkspace(ws);
    expect(dsl).toContain('"REPROVADO_FALTA"');
    expect(dsl).toContain('"STATUS \\"OK\\" \\\\ FIM"');
    ws.dispose();
  });

  it('deve configurar ge_status como dropdown com catálogo e texto livre sem catálogo, e restringir ge_retornar por tipo', () => {
    registrarBlocosGradeEngine();
    const ws = new Blockly.Workspace();
    const ret = ws.newBlock('ge_retornar');
    const status = ws.newBlock('ge_status');

    configurarTipoSaidaWorkspace(ws, 'NUMERIC', []);
    expect(ret.getInput('VALUE')?.connection?.getCheck()).toEqual(['Number']);

    configurarTipoSaidaWorkspace(ws, 'CATEGORICAL', ['APROVADO', 'EXAME']);
    expect(ret.getInput('VALUE')?.connection?.getCheck()).toEqual(['Number', 'String']);
    expect(status.getField('VALUE') instanceof Blockly.FieldDropdown).toBeTrue();

    configurarTipoSaidaWorkspace(ws, 'CATEGORICAL', []);
    expect(status.getField('VALUE') instanceof Blockly.FieldTextInput).toBeTrue();
    ws.dispose();
  });

  it('deve usar bloco inicial ge_formula_root_categorica para retorno exclusivamente categórico e ge_formula_root para numérico', () => {
    registrarBlocosGradeEngine();
    const ws = new Blockly.Workspace();

    const rootCat = ws.newBlock('ge_formula_root_categorica');
    const retCat = ws.newBlock('ge_retornar');
    rootCat.nextConnection!.connect(retCat.previousConnection!);
    atualizarChecksRetornarPorRaiz(ws);

    const stCat = ws.newBlock('ge_status');
    const numCat = ws.newBlock('ge_numero');
    expect(detectarTipoSaidaDoWorkspace(ws)).toBe('CATEGORICAL');
    expect(ws.connectionChecker.canConnect(stCat.outputConnection!, retCat.getInput('VALUE')!.connection!, false)).toBeTrue();
    expect(ws.connectionChecker.canConnect(numCat.outputConnection!, retCat.getInput('VALUE')!.connection!, false)).toBeFalse();

    ws.clear();
    const rootNum = ws.newBlock('ge_formula_root');
    const retNum = ws.newBlock('ge_retornar');
    rootNum.nextConnection!.connect(retNum.previousConnection!);
    atualizarChecksRetornarPorRaiz(ws);

    const stNum = ws.newBlock('ge_status');
    const numNum = ws.newBlock('ge_numero');
    expect(detectarTipoSaidaDoWorkspace(ws)).toBe('NUMERIC');
    expect(ws.connectionChecker.canConnect(numNum.outputConnection!, retNum.getInput('VALUE')!.connection!, false)).toBeTrue();
    expect(ws.connectionChecker.canConnect(stNum.outputConnection!, retNum.getInput('VALUE')!.connection!, false)).toBeFalse();

    ws.dispose();
  });
});
