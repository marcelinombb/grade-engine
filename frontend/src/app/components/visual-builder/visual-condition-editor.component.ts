import { ChangeDetectionStrategy, Component, inject, input, output } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { CdkDragDrop, DragDropModule, moveItemInArray } from '@angular/cdk/drag-drop';
import { ComparadorVisual, VisualClausula, VisualCondicao, VisualExpr } from '../../models/visual-formula.model';
import { FormulaVisualMapperService } from '../../services/formula-visual-mapper.service';
import { VisualExprEditorComponent } from './visual-expr-editor.component';

@Component({
  selector: 'app-visual-condition-editor',
  standalone: true,
  imports: [CommonModule, FormsModule, DragDropModule, VisualExprEditorComponent],
  templateUrl: './visual-condition-editor.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class VisualConditionEditorComponent {
  private mapper = inject(FormulaVisualMapperService);

  readonly condicao = input.required<VisualCondicao>();
  readonly variaveis = input<string[]>([]);
  readonly condicaoChange = output<VisualCondicao>();

  readonly comparadores: { op: ComparadorVisual; label: string }[] = [
    { op: '>=', label: '>=' },
    { op: '<=', label: '<=' },
    { op: '>', label: '>' },
    { op: '<', label: '<' },
    { op: '=', label: '=' },
    { op: '!=', label: '!=' }
  ];

  alternarNegacaoGlobal(): void {
    const c = this.condicao();
    this.condicaoChange.emit({ ...c, negadaGlobal: !c.negadaGlobal });
  }

  atualizarLivre(texto: string): void {
    const c = this.condicao();
    this.condicaoChange.emit({ ...c, expressaoLivre: texto });
  }

  converterParaClausulas(): void {
    this.condicaoChange.emit({
      negadaGlobal: false,
      clausulas: [this.mapper.criarClausulaPadrao(this.variaveis(), 'E')]
    });
  }

  atualizarClausula(indice: number, patch: Partial<VisualClausula>): void {
    const c = this.condicao();
    const clausulas = c.clausulas.map((cl, i) => (i === indice ? { ...cl, ...patch } : cl));
    this.condicaoChange.emit({ ...c, clausulas });
  }

  atualizarOperandoClausula(indice: number, lado: 'esquerda' | 'direita', expr: VisualExpr): void {
    this.atualizarClausula(indice, { [lado]: expr });
  }

  adicionarClausula(op: 'E' | 'OU'): void {
    const c = this.condicao();
    this.condicaoChange.emit({
      ...c,
      clausulas: [...c.clausulas, this.mapper.criarClausulaPadrao(this.variaveis(), op)]
    });
  }

  removerClausula(indice: number): void {
    const c = this.condicao();
    if (c.clausulas.length <= 1) return;
    this.condicaoChange.emit({
      ...c,
      clausulas: c.clausulas.filter((_, i) => i !== indice)
    });
  }

  reordenarClausulas(event: CdkDragDrop<VisualClausula[]>): void {
    const c = this.condicao();
    const clausulas = [...c.clausulas];
    moveItemInArray(clausulas, event.previousIndex, event.currentIndex);
    this.condicaoChange.emit({ ...c, clausulas });
  }
}
