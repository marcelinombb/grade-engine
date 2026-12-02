import { ChangeDetectionStrategy, Component, effect, inject, input, output, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { TrilhaExecucaoVisual, VisualBlock, VisualFormulaDoc } from '../../models/visual-formula.model';
import { FormulaVisualMapperService } from '../../services/formula-visual-mapper.service';
import { VisualBlockEditorComponent } from './visual-block-editor.component';

@Component({
  selector: 'app-formula-visual-builder',
  standalone: true,
  imports: [CommonModule, FormsModule, VisualBlockEditorComponent],
  templateUrl: './formula-visual-builder.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class FormulaVisualBuilderComponent {
  private mapper = inject(FormulaVisualMapperService);

  readonly expression = input<string>('');
  readonly schemaVariables = input<string[]>([]);
  readonly trilha = input<TrilhaExecucaoVisual | null>(null);
  readonly expressionChange = output<string>();

  readonly doc = signal<VisualFormulaDoc>({
    comentarioCabecalho: '',
    blocoRaiz: {
      id: 'blk_init',
      definicoes: [],
      saida: { kind: 'retornar', expr: { kind: 'numero', valor: 0, porcentagem: false } }
    }
  });
  readonly syncWarning = signal<string>('');

  private lastEmittedDsl: string | null = null;

  constructor() {
    effect(() => {
      const expr = this.expression() || '';
      if (this.lastEmittedDsl !== null && expr === this.lastEmittedDsl) {
        return;
      }

      const trimmed = expr.trim();
      if (!trimmed) {
        const primeiraVar = this.schemaVariables()[0];
        this.doc.set({
          comentarioCabecalho: '',
          blocoRaiz: {
            id: 'blk_empty',
            definicoes: [],
            saida: {
              kind: 'retornar',
              expr: primeiraVar
                ? { kind: 'variavel', nome: primeiraVar }
                : { kind: 'numero', valor: 0, porcentagem: false }
            }
          }
        });
        this.syncWarning.set('');
        return;
      }

      const validador = window.validarFormula;
      if (typeof validador !== 'function') {
        return;
      }
      const res = validador(expr);
      if (res.valida && res.ast) {
        this.doc.set(this.mapper.astParaVisual(expr, res.ast));
        this.syncWarning.set('');
      } else {
        this.syncWarning.set(
          `Código DSL em edição possui erro de sintaxe (${res.erro || 'inválido'}). Exibindo última estrutura válida.`
        );
      }
    });
  }

  atualizarComentario(comentarioCabecalho: string): void {
    const atualizado: VisualFormulaDoc = { ...this.doc(), comentarioCabecalho };
    this.emitirAlteracao(atualizado);
  }

  atualizarBlocoRaiz(blocoRaiz: VisualBlock): void {
    const atualizado: VisualFormulaDoc = { ...this.doc(), blocoRaiz };
    this.emitirAlteracao(atualizado);
  }

  private emitirAlteracao(atualizado: VisualFormulaDoc): void {
    this.mapper.anotarCaminhos(atualizado.blocoRaiz, 'root');
    this.doc.set(atualizado);
    const dsl = this.mapper.visualParaDsl(atualizado);
    this.lastEmittedDsl = dsl;
    this.syncWarning.set('');
    this.expressionChange.emit(dsl);
  }
}
