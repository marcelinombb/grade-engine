export type AstNode =
  | { tipo: 'Numero'; valor: number; porcentagem?: boolean }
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
  | { tipo: 'Funcao'; nome: string; args: AstNode[] };

export interface TrilhaExecucaoVisual {
  variaveis: Record<string, string>;
  condicoes: Record<string, boolean>;
  caminhosAtivos: string[];
}

export type ComparadorVisual = '>' | '<' | '>=' | '<=' | '=' | '!=';
export type OperadorAritmetico = '+' | '-' | '*' | '/';

export type FuncaoVisualNome =
  | 'MEDIA'
  | 'MEDIA_PONDERADA'
  | 'SE_VAZIO'
  | 'LIMITAR'
  | 'MAIOR'
  | 'MENOR'
  | 'SOMA'
  | 'MEDIA_MAIORES'
  | 'ARRED';

export interface ParPonderado {
  id: string;
  nota: VisualExpr;
  peso: VisualExpr;
}

export type VisualExpr =
  | { kind: 'variavel'; nome: string }
  | { kind: 'numero'; valor: number; porcentagem: boolean }
  | { kind: 'operacao'; operador: OperadorAritmetico; esquerda: VisualExpr; direita: VisualExpr }
  | { kind: 'funcao'; nome: FuncaoVisualNome; args: VisualExpr[]; pares?: ParPonderado[] }
  | { kind: 'livre'; texto: string };

export interface VisualClausula {
  id: string;
  operadorLogicoAntes: 'E' | 'OU';
  negada: boolean;
  esquerda: VisualExpr;
  comparador: ComparadorVisual;
  direita: VisualExpr;
}

export interface VisualCondicao {
  negadaGlobal: boolean;
  clausulas: VisualClausula[];
  expressaoLivre?: string;
}

export interface VisualDefinicao {
  id: string;
  nome: string;
  valor: VisualExpr;
  astPath?: string;
}

export interface VisualCasoSe {
  id: string;
  condicao: VisualCondicao;
  entao: VisualBlock;
  sePath?: string;
  branchPath?: string;
}

export type VisualBlockOutput =
  | { kind: 'retornar'; expr: VisualExpr }
  | {
      kind: 'decisao';
      casos: VisualCasoSe[];
      senao: VisualBlock;
      elsePath?: string;
      lastSePath?: string;
    };

export interface VisualBlock {
  id: string;
  definicoes: VisualDefinicao[];
  saida: VisualBlockOutput;
  astPath?: string;
}

export interface VisualFormulaDoc {
  comentarioCabecalho: string;
  blocoRaiz: VisualBlock;
}
