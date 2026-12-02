import { ChangeDetectionStrategy, Component, output } from '@angular/core';

/**
 * Aba "Guia de Fórmulas": documentação da DSL (Portugol, operadores, catálogo de
 * funções) e receitas acadêmicas prontas. Componente puramente apresentacional:
 * emite a expressão escolhida para que o container a carregue no editor.
 */
@Component({
  selector: 'app-guia-formulas',
  standalone: true,
  templateUrl: './guia-formulas.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class GuiaFormulasComponent {
  readonly receita = output<string>();
}
