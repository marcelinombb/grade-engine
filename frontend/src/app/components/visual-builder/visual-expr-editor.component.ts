import { ChangeDetectionStrategy, Component, computed, inject, input, output } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { CdkDragDrop, DragDropModule, moveItemInArray } from '@angular/cdk/drag-drop';
import {
  FuncaoVisualNome,
  OperadorAritmetico,
  ParPonderado,
  VisualExpr
} from '../../models/visual-formula.model';
import { FormulaVisualMapperService } from '../../services/formula-visual-mapper.service';

@Component({
  selector: 'app-visual-expr-editor',
  standalone: true,
  imports: [CommonModule, FormsModule, DragDropModule],
  templateUrl: './visual-expr-editor.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class VisualExprEditorComponent {
  private mapper = inject(FormulaVisualMapperService);

  readonly expr = input.required<VisualExpr>();
  readonly variaveis = input<string[]>([]);
  readonly compacto = input<boolean>(false);
  readonly exprChange = output<VisualExpr>();

  readonly funcoesDisponiveis: { nome: FuncaoVisualNome; label: string }[] = [
    { nome: 'MEDIA', label: 'MEDIA (Média simples)' },
    { nome: 'MEDIA_PONDERADA', label: 'MEDIA_PONDERADA (Nota × Peso)' },
    { nome: 'SE_VAZIO', label: 'SE_VAZIO (Valor padrão)' },
    { nome: 'LIMITAR', label: 'LIMITAR (Piso e Teto)' },
    { nome: 'MAIOR', label: 'MAIOR (Máximo)' },
    { nome: 'MENOR', label: 'MENOR (Mínimo)' },
    { nome: 'SOMA', label: 'SOMA (Somatório)' },
    { nome: 'MEDIA_MAIORES', label: 'MEDIA_MAIORES (N maiores)' },
    { nome: 'ARRED', label: 'ARRED (Arredondar)' }
  ];

  readonly opcoesVariavel = computed<string[]>(() => {
    const base = this.variaveis();
    const atual = this.expr();
    if (atual.kind === 'variavel' && atual.nome && !base.includes(atual.nome)) {
      return [atual.nome, ...base];
    }
    return base.length > 0 ? base : ['N1'];
  });

  trocarTipo(novoKind: VisualExpr['kind']): void {
    const atual = this.expr();
    if (atual.kind === novoKind) return;
    if (novoKind === 'livre') {
      this.exprChange.emit({ kind: 'livre', texto: this.mapper.serializarExpr(atual) });
      return;
    }
    this.exprChange.emit(this.mapper.criarExprPadrao(novoKind, this.variaveis()));
  }

  atualizarVariavel(nome: string): void {
    this.exprChange.emit({ kind: 'variavel', nome });
  }

  atualizarNumero(valorRaw: number | string): void {
    const atual = this.expr();
    if (atual.kind !== 'numero') return;
    const num = Number(valorRaw);
    this.exprChange.emit({
      kind: 'numero',
      valor: Number.isFinite(num) ? num : 0,
      porcentagem: atual.porcentagem
    });
  }

  alternarPorcentagem(): void {
    const atual = this.expr();
    if (atual.kind !== 'numero') return;
    this.exprChange.emit({
      kind: 'numero',
      valor: atual.valor,
      porcentagem: !atual.porcentagem
    });
  }

  atualizarOperador(operador: OperadorAritmetico): void {
    const atual = this.expr();
    if (atual.kind !== 'operacao') return;
    this.exprChange.emit({ ...atual, operador });
  }

  atualizarOperando(lado: 'esquerda' | 'direita', novo: VisualExpr): void {
    const atual = this.expr();
    if (atual.kind !== 'operacao') return;
    this.exprChange.emit({ ...atual, [lado]: novo });
  }

  trocarFuncao(nome: FuncaoVisualNome): void {
    const atual = this.expr();
    if (atual.kind !== 'funcao' || atual.nome === nome) return;
    const padrao = this.mapper.criarFuncaoPadrao(nome, this.variaveis());
    if (padrao.kind !== 'funcao') return;

    // Preserva os argumentos existentes quando compatível
    if (nome === 'MEDIA' || nome === 'SOMA' || nome === 'MAIOR' || nome === 'MENOR') {
      const existentes = atual.args.length > 0 ? [...atual.args] : padrao.args;
      this.exprChange.emit({ kind: 'funcao', nome, args: existentes });
      return;
    }
    this.exprChange.emit(padrao);
  }

  atualizarArg(indice: number, novo: VisualExpr): void {
    const atual = this.expr();
    if (atual.kind !== 'funcao') return;
    const args = atual.args.map((a, i) => (i === indice ? novo : a));
    this.exprChange.emit({ ...atual, args });
  }

  adicionarArg(): void {
    const atual = this.expr();
    if (atual.kind !== 'funcao') return;
    const novaVar = this.variaveis()[atual.args.length % Math.max(1, this.variaveis().length)] || 'N1';
    this.exprChange.emit({
      ...atual,
      args: [...atual.args, { kind: 'variavel', nome: novaVar }]
    });
  }

  removerArg(indice: number, minimo = 1): void {
    const atual = this.expr();
    if (atual.kind !== 'funcao' || atual.args.length <= minimo) return;
    this.exprChange.emit({
      ...atual,
      args: atual.args.filter((_, i) => i !== indice)
    });
  }

  reordenarArgs(event: CdkDragDrop<VisualExpr[]>, offset = 0): void {
    const atual = this.expr();
    if (atual.kind !== 'funcao') return;
    const args = [...atual.args];
    moveItemInArray(args, event.previousIndex + offset, event.currentIndex + offset);
    this.exprChange.emit({ ...atual, args });
  }

  atualizarPar(indice: number, campo: 'nota' | 'peso', novo: VisualExpr): void {
    const atual = this.expr();
    if (atual.kind !== 'funcao' || !atual.pares) return;
    const pares = atual.pares.map((p, i) => (i === indice ? { ...p, [campo]: novo } : p));
    this.exprChange.emit({ ...atual, pares });
  }

  adicionarPar(): void {
    const atual = this.expr();
    if (atual.kind !== 'funcao') return;
    const pares = [...(atual.pares || [])];
    const novaVar = this.variaveis()[pares.length % Math.max(1, this.variaveis().length)] || 'N1';
    pares.push({
      id: 'par_' + Date.now() + '_' + pares.length,
      nota: { kind: 'variavel', nome: novaVar },
      peso: { kind: 'numero', valor: 1, porcentagem: false }
    });
    this.exprChange.emit({ ...atual, pares });
  }

  removerPar(indice: number): void {
    const atual = this.expr();
    if (atual.kind !== 'funcao' || !atual.pares || atual.pares.length <= 1) return;
    this.exprChange.emit({
      ...atual,
      pares: atual.pares.filter((_, i) => i !== indice)
    });
  }

  reordenarPares(event: CdkDragDrop<ParPonderado[]>): void {
    const atual = this.expr();
    if (atual.kind !== 'funcao' || !atual.pares) return;
    const pares = [...atual.pares];
    moveItemInArray(pares, event.previousIndex, event.currentIndex);
    this.exprChange.emit({ ...atual, pares });
  }

  atualizarLivre(texto: string): void {
    this.exprChange.emit({ kind: 'livre', texto });
  }
}
