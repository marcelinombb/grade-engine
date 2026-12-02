import { ChangeDetectionStrategy, Component, computed, inject, input, output } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { CdkDragDrop, DragDropModule, moveItemInArray } from '@angular/cdk/drag-drop';
import {
  TrilhaExecucaoVisual,
  VisualBlock,
  VisualCasoSe,
  VisualCondicao,
  VisualDefinicao,
  VisualExpr
} from '../../models/visual-formula.model';
import { FormulaVisualMapperService } from '../../services/formula-visual-mapper.service';
import { VisualExprEditorComponent } from './visual-expr-editor.component';
import { VisualConditionEditorComponent } from './visual-condition-editor.component';

@Component({
  selector: 'app-visual-block-editor',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    DragDropModule,
    VisualExprEditorComponent,
    VisualConditionEditorComponent
  ],
  templateUrl: './visual-block-editor.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class VisualBlockEditorComponent {
  private mapper = inject(FormulaVisualMapperService);

  readonly bloco = input.required<VisualBlock>();
  readonly variaveisBase = input<string[]>([]);
  readonly trilha = input<TrilhaExecucaoVisual | null>(null);
  readonly profundidade = input<number>(0);
  readonly blocoChange = output<VisualBlock>();

  readonly variaveisSaida = computed<string[]>(() => {
    const locais = this.bloco().definicoes.map(d => d.nome).filter(Boolean);
    return Array.from(new Set([...this.variaveisBase(), ...locais]));
  });

  variaveisParaDefinicao(indice: number): string[] {
    const anteriores = this.bloco().definicoes.slice(0, indice).map(d => d.nome).filter(Boolean);
    return Array.from(new Set([...this.variaveisBase(), ...anteriores]));
  }

  valorAoVivo(astPath?: string): string | null {
    if (!astPath) return null;
    const t = this.trilha();
    return t && astPath in t.variaveis ? t.variaveis[astPath] : null;
  }

  statusCasoAoVivo(caso: VisualCasoSe): 'ativo' | 'inativo' | null {
    const t = this.trilha();
    if (!t || !caso.sePath || !caso.branchPath) return null;
    if (t.caminhosAtivos.includes(caso.branchPath)) return 'ativo';
    if (caso.sePath in t.condicoes) return 'inativo';
    return null;
  }

  statusSenaoAoVivo(elsePath?: string, lastSePath?: string): 'ativo' | 'inativo' | null {
    const t = this.trilha();
    if (!t || !elsePath || !lastSePath) return null;
    if (t.caminhosAtivos.includes(elsePath)) return 'ativo';
    if (lastSePath in t.condicoes) return 'inativo';
    return null;
  }

  // Etapas DEFINIR
  adicionarDefinicao(): void {
    const b = this.bloco();
    const nova = this.mapper.criarDefinicaoPadrao(this.variaveisSaida(), b.definicoes.length);
    this.blocoChange.emit({ ...b, definicoes: [...b.definicoes, nova] });
  }

  atualizarNomeDefinicao(indice: number, nome: string): void {
    const b = this.bloco();
    const definicoes = b.definicoes.map((d, i) => (i === indice ? { ...d, nome } : d));
    this.blocoChange.emit({ ...b, definicoes });
  }

  atualizarValorDefinicao(indice: number, valor: VisualExpr): void {
    const b = this.bloco();
    const definicoes = b.definicoes.map((d, i) => (i === indice ? { ...d, valor } : d));
    this.blocoChange.emit({ ...b, definicoes });
  }

  removerDefinicao(indice: number): void {
    const b = this.bloco();
    this.blocoChange.emit({ ...b, definicoes: b.definicoes.filter((_, i) => i !== indice) });
  }

  reordenarDefinicoes(event: CdkDragDrop<VisualDefinicao[]>): void {
    const b = this.bloco();
    const definicoes = [...b.definicoes];
    moveItemInArray(definicoes, event.previousIndex, event.currentIndex);
    this.blocoChange.emit({ ...b, definicoes });
  }

  // Saída direta
  atualizarRetorno(expr: VisualExpr): void {
    const b = this.bloco();
    this.blocoChange.emit({ ...b, saida: { kind: 'retornar', expr } });
  }

  converterParaDecisao(): void {
    const b = this.bloco();
    if (b.saida.kind !== 'retornar') return;
    const dec = this.mapper.criarBlocoDecisao(b.saida.expr, this.variaveisSaida());
    this.blocoChange.emit({ ...b, saida: dec.saida });
  }

  // Ramos SE / SENAO SE / SENAO
  atualizarCondicaoCaso(indice: number, condicao: VisualCondicao): void {
    const b = this.bloco();
    if (b.saida.kind !== 'decisao') return;
    const casos = b.saida.casos.map((c, i) => (i === indice ? { ...c, condicao } : c));
    this.blocoChange.emit({ ...b, saida: { ...b.saida, casos } });
  }

  atualizarBlocoCaso(indice: number, entao: VisualBlock): void {
    const b = this.bloco();
    if (b.saida.kind !== 'decisao') return;
    const casos = b.saida.casos.map((c, i) => (i === indice ? { ...c, entao } : c));
    this.blocoChange.emit({ ...b, saida: { ...b.saida, casos } });
  }

  adicionarCasoSe(): void {
    const b = this.bloco();
    if (b.saida.kind !== 'decisao') return;
    const novo = this.mapper.criarCasoSePadrao(this.variaveisSaida());
    this.blocoChange.emit({
      ...b,
      saida: { ...b.saida, casos: [...b.saida.casos, novo] }
    });
  }

  removerCasoSe(indice: number): void {
    const b = this.bloco();
    if (b.saida.kind !== 'decisao') return;
    if (b.saida.casos.length <= 1) {
      this.simplificarParaRetorno();
      return;
    }
    this.blocoChange.emit({
      ...b,
      saida: { ...b.saida, casos: b.saida.casos.filter((_, i) => i !== indice) }
    });
  }

  reordenarCasosSe(event: CdkDragDrop<VisualCasoSe[]>): void {
    const b = this.bloco();
    if (b.saida.kind !== 'decisao') return;
    const casos = [...b.saida.casos];
    moveItemInArray(casos, event.previousIndex, event.currentIndex);
    this.blocoChange.emit({ ...b, saida: { ...b.saida, casos } });
  }

  atualizarBlocoSenao(senao: VisualBlock): void {
    const b = this.bloco();
    if (b.saida.kind !== 'decisao') return;
    this.blocoChange.emit({ ...b, saida: { ...b.saida, senao } });
  }

  simplificarParaRetorno(): void {
    const b = this.bloco();
    if (b.saida.kind !== 'decisao') return;
    const primeiro = b.saida.casos[0]?.entao;
    const expr: VisualExpr = primeiro && primeiro.saida.kind === 'retornar'
      ? primeiro.saida.expr
      : { kind: 'numero', valor: 0, porcentagem: false };
    this.blocoChange.emit({ ...b, saida: { kind: 'retornar', expr } });
  }
}
