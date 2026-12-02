import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { AppComponent } from './app.component';
import { ToastService } from './services/toast.service';
import { OfflineStoreService } from './services/offline-store.service';
import { GovernanceService } from './services/governance.service';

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
