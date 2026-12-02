import {
  AfterViewInit,
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  HostListener,
  OnDestroy,
  ViewChild,
  computed,
  effect,
  input,
  output,
  signal
} from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import * as Blockly from 'blockly';
import { TrilhaExecucaoVisual } from '../../models/visual-formula.model';
import {
  criarTemaGradeEngine,
  criarToolboxConfig,
  registrarBlocosGradeEngine
} from '../../blockly/grade-engine-blocks';
import { gerarDslDoWorkspace } from '../../blockly/dsl-code-generator';
import { astParaEstadoBlockly, extrairComentarioCabecalho } from '../../blockly/ast-to-blockly';

@Component({
  selector: 'app-blockly-formula-builder',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './blockly-formula-builder.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class BlocklyFormulaBuilderComponent implements AfterViewInit, OnDestroy {
  @ViewChild('blocklyDiv', { static: true })
  private blocklyDiv!: ElementRef<HTMLDivElement>;

  readonly expression = input<string>('');
  readonly schemaVariables = input<string[]>([]);
  readonly trilha = input<TrilhaExecucaoVisual | null>(null);
  readonly expanded = input<boolean>(false);
  readonly expressionChange = output<string>();
  readonly toggleExpand = output<void>();

  readonly comentarioCabecalho = signal<string>('');
  readonly syncWarning = signal<string>('');
  readonly canUndo = signal<boolean>(false);
  readonly canRedo = signal<boolean>(false);

  readonly variaveisAoVivo = computed<{ label: string; valor: string }[]>(() => {
    const t = this.trilha();
    if (!t) return [];
    return Object.entries(t.variaveis).map(([path, valor]) => ({
      label: path.replace(/^root\./, ''),
      valor
    }));
  });

  private workspace: Blockly.WorkspaceSvg | null = null;
  private resizeObserver: ResizeObserver | null = null;
  private isLoadingFromDsl = false;
  private lastEmittedDsl: string | null = null;

  constructor() {
    effect(() => {
      const expr = this.expression() || '';
      if (!this.workspace) return;
      if (this.lastEmittedDsl !== null && expr === this.lastEmittedDsl) return;
      this.carregarDslNoWorkspace(expr);
    });
  }

  ngAfterViewInit(): void {
    registrarBlocosGradeEngine();
    const container = this.blocklyDiv.nativeElement;

    this.workspace = Blockly.inject(container, {
      toolbox: criarToolboxConfig(),
      renderer: 'zelos',
      theme: criarTemaGradeEngine(),
      grid: { spacing: 20, length: 3, colour: '#1b2936', snap: true },
      zoom: {
        controls: true,
        wheel: false,
        startScale: 0.95,
        maxScale: 1.8,
        minScale: 0.45,
        scaleSpeed: 1.15
      },
      trashcan: true,
      sounds: false
    });

    this.workspace.registerToolboxCategoryCallback('GE_VARS', () => this.construirFlyoutVariaveis());

    this.resizeObserver = new ResizeObserver(() => {
      if (this.workspace) {
        Blockly.svgResize(this.workspace);
      }
    });
    this.resizeObserver.observe(container);

    this.workspace.addChangeListener((event: Blockly.Events.Abstract) => {
      if (this.isLoadingFromDsl || !this.workspace) {
        return;
      }
      this.atualizarEstadoUndoRedo();
      if (event.isUiEvent || this.workspace.isDragging()) {
        return;
      }
      if (
        event.type === Blockly.Events.FINISHED_LOADING ||
        event.type === Blockly.Events.VIEWPORT_CHANGE ||
        event.type === Blockly.Events.TOOLBOX_ITEM_SELECT
      ) {
        return;
      }
      this.emitirDoWorkspace();
    });

    this.carregarDslNoWorkspace(this.expression() || '');
  }

  ngOnDestroy(): void {
    this.resizeObserver?.disconnect();
    this.workspace?.dispose();
    this.workspace = null;
  }

  atualizarComentario(texto: string): void {
    this.comentarioCabecalho.set(texto);
    this.emitirDoWorkspace();
  }

  organizarBlocos(): void {
    if (!this.workspace) return;
    this.workspace.cleanUp();
    this.workspace.scrollCenter();
  }

  ajustarZoom(): void {
    this.workspace?.zoomToFit();
  }

  desfazer(): void {
    if (!this.workspace || this.workspace.isDragging()) return;
    if (this.workspace.getUndoStack().length === 0) return;
    this.workspace.hideChaff();
    this.workspace.undo(false);
    this.atualizarEstadoUndoRedo();
    this.emitirDoWorkspace();
  }

  refazer(): void {
    if (!this.workspace || this.workspace.isDragging()) return;
    if (this.workspace.getRedoStack().length === 0) return;
    this.workspace.hideChaff();
    this.workspace.undo(true);
    this.atualizarEstadoUndoRedo();
    this.emitirDoWorkspace();
  }

  @HostListener('window:keydown', ['$event'])
  aoPressionarTecla(event: KeyboardEvent): void {
    if (event.defaultPrevented || !this.workspace || this.workspace.isDragging()) {
      return;
    }
    const alvo = event.target as HTMLElement | null;
    if (
      alvo &&
      (alvo.tagName === 'INPUT' ||
        alvo.tagName === 'TEXTAREA' ||
        alvo.tagName === 'SELECT' ||
        alvo.isContentEditable)
    ) {
      return;
    }
    if (!(event.ctrlKey || event.metaKey) || event.altKey) {
      return;
    }
    const key = event.key.toLowerCase();
    if (key === 'z' && !event.shiftKey) {
      event.preventDefault();
      this.desfazer();
    } else if (key === 'y' || (key === 'z' && event.shiftKey)) {
      event.preventDefault();
      this.refazer();
    }
  }

  private atualizarEstadoUndoRedo(): void {
    if (!this.workspace) {
      this.canUndo.set(false);
      this.canRedo.set(false);
      return;
    }
    this.canUndo.set(this.workspace.getUndoStack().length > 0);
    this.canRedo.set(this.workspace.getRedoStack().length > 0);
  }

  private emitirDoWorkspace(): void {
    if (!this.workspace) return;
    const dsl = gerarDslDoWorkspace(this.workspace, this.comentarioCabecalho());
    if (!dsl.trim() || dsl === this.lastEmittedDsl) return;
    this.lastEmittedDsl = dsl;
    this.syncWarning.set('');
    this.expressionChange.emit(dsl);
  }

  private carregarDslNoWorkspace(expr: string): void {
    if (!this.workspace) return;
    const trimmed = expr.trim();
    if (!trimmed) {
      this.comentarioCabecalho.set('');
      const primeira = this.schemaVariables()[0] || 'N1';
      this.carregarEstadoSeguro({
        blocks: {
          languageVersion: 0,
          blocks: [
            {
              type: 'ge_formula_root',
              x: 24,
              y: 24,
              next: {
                block: {
                  type: 'ge_retornar',
                  inputs: { VALUE: { block: { type: 'ge_variavel', fields: { NAME: primeira } } } }
                }
              }
            }
          ]
        }
      });
      this.lastEmittedDsl = expr;
      this.syncWarning.set('');
      return;
    }

    const validador = window.validarFormula;
    if (typeof validador !== 'function') return;
    const res = validador(expr);
    if (res.valida && res.ast) {
      this.comentarioCabecalho.set(extrairComentarioCabecalho(expr));
      this.carregarEstadoSeguro(astParaEstadoBlockly(res.ast));
      this.lastEmittedDsl = expr;
      this.syncWarning.set('');
    } else {
      this.syncWarning.set(
        `Código DSL em edição possui erro de sintaxe (${res.erro || 'inválido'}). Exibindo última estrutura válida.`
      );
    }
  }

  private carregarEstadoSeguro(state: Record<string, unknown>): void {
    if (!this.workspace) return;
    const wasEnabled = Blockly.Events.isEnabled();
    try {
      this.isLoadingFromDsl = true;
      if (wasEnabled) Blockly.Events.disable();
      this.workspace.clear();
      Blockly.serialization.workspaces.load(state, this.workspace);
      this.workspace.clearUndo();
    } finally {
      if (wasEnabled) Blockly.Events.enable();
      this.isLoadingFromDsl = false;
      this.atualizarEstadoUndoRedo();
    }
  }

  private construirFlyoutVariaveis(): Blockly.utils.toolbox.FlyoutItemInfoArray {
    const schemaVars = this.schemaVariables().length > 0 ? this.schemaVariables() : ['N1'];
    const schemaSet = new Set(schemaVars);

    const definidas = new Set<string>();
    if (this.workspace) {
      for (const blk of this.workspace.getBlocksByType('ge_definir', false)) {
        const nome = ((blk.getFieldValue('NAME') as string) || '').trim();
        if (nome && !schemaSet.has(nome)) {
          definidas.add(nome);
        }
      }
    }

    const itens: Blockly.utils.toolbox.FlyoutItemInfoArray = [
      { kind: 'label', text: 'Entradas do Schema' },
      ...schemaVars.map(nome => ({
        kind: 'block',
        type: 'ge_variavel',
        fields: { NAME: nome }
      }))
    ];

    if (definidas.size > 0) {
      itens.push({ kind: 'label', text: 'Variáveis (DEFINIR)' });
      for (const nome of definidas) {
        itens.push({
          kind: 'block',
          type: 'ge_variavel',
          fields: { NAME: nome }
        });
      }
    }

    return itens;
  }
}
