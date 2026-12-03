export type AstNode =
  | { tipo: 'Numero'; valor: number; porcentagem?: boolean }
  | { tipo: 'Texto'; valor: string }
  | { tipo: 'Variavel'; nome: string }
  | { tipo: 'Soma'; esquerda: AstNode; direita: AstNode }
  | { tipo: 'Subtracao'; esquerda: AstNode; direita: AstNode }
  | { tipo: 'Multiplicacao'; esquerda: AstNode; direita: AstNode }
  | { tipo: 'Divisao'; esquerda: AstNode; direita: AstNode }
  | { tipo: 'Maior'; esquerda: AstNode; direita: AstNode }
  | { tipo: 'Menor'; esquerda: AstNode; direita: AstNode }
  | { tipo: 'MaiorIgual'; esquerda: AstNode; direita: AstNode }
  | { tipo: 'MenorIgual'; esquerda: AstNode; direita: AstNode }
  | { tipo: 'Igual'; esquerda: AstNode; direita: AstNode }
  | { tipo: 'Diferente'; esquerda: AstNode; direita: AstNode }
  | { tipo: 'LogicoE'; esquerda: AstNode; direita: AstNode }
  | { tipo: 'LogicoOu'; esquerda: AstNode; direita: AstNode }
  | { tipo: 'LogicoNao'; expr: AstNode }
  | { tipo: 'Bloco'; declaracoes: { nome: string; valor: AstNode }[]; resultado: AstNode }
  | { tipo: 'Caso'; ramos: { condicao: AstNode; resultado: AstNode }[]; senao: AstNode }
  | { tipo: 'Funcao'; nome: string; args: AstNode[] };

export interface TrilhaExecucaoVisual {
  variaveis: Record<string, string>;
  condicoes: Record<string, boolean>;
  caminhosAtivos: string[];
}
