import { Injectable } from '@angular/core';
import {
  AstNode,
  ComparadorVisual,
  FuncaoVisualNome,
  OperadorAritmetico,
  ParPonderado,
  VisualBlock,
  VisualCasoSe,
  VisualClausula,
  VisualCondicao,
  VisualDefinicao,
  VisualExpr,
  VisualFormulaDoc
} from '../models/visual-formula.model';

const ALIAS_FUNCAO: Record<string, FuncaoVisualNome> = {
  media: 'MEDIA',
  media_ponderada: 'MEDIA_PONDERADA',
  se_vazio: 'SE_VAZIO',
  limitar: 'LIMITAR',
  clamp: 'LIMITAR',
  max: 'MAIOR',
  maximo: 'MAIOR',
  'máximo': 'MAIOR',
  maior: 'MAIOR',
  min: 'MENOR',
  minimo: 'MENOR',
  'mínimo': 'MENOR',
  menor: 'MENOR',
  soma: 'SOMA',
  sum: 'SOMA',
  media_maiores: 'MEDIA_MAIORES',
  arred: 'ARRED',
  round: 'ARRED'
};

const COMPARADOR_MAP: Record<string, ComparadorVisual> = {
  Maior: '>',
  Menor: '<',
  MaiorIgual: '>=',
  MenorIgual: '<=',
  Igual: '=',
  Diferente: '!='
};

const OP_ARIT_MAP: Record<string, OperadorAritmetico> = {
  Soma: '+',
  Subtracao: '-',
  Multiplicacao: '*',
  Divisao: '/'
};

@Injectable({
  providedIn: 'root'
})
export class FormulaVisualMapperService {
  private seq = 1;

  private novoId(prefixo = 'n'): string {
    return `${prefixo}_${this.seq++}`;
  }

  extrairComentarioCabecalho(dsl: string): string {
    const linhas = (dsl || '').replace(/\r\n/g, '\n').split('\n');
    const comentarios: string[] = [];
    for (const linha of linhas) {
      const trim = linha.trim();
      if (trim.startsWith('//')) {
        comentarios.push(trim.slice(2).replace(/^\s/, ''));
      } else if (trim === '' && comentarios.length === 0) {
        continue;
      } else {
        break;
      }
    }
    return comentarios.join('\n');
  }

  astParaVisual(dsl: string, ast: AstNode): VisualFormulaDoc {
    const comentarioCabecalho = this.extrairComentarioCabecalho(dsl);
    const blocoRaiz = this.astParaBloco(ast);
    this.anotarCaminhos(blocoRaiz, 'root');
    return { comentarioCabecalho, blocoRaiz };
  }

  anotarCaminhos(bloco: VisualBlock, basePath = 'root'): void {
    bloco.astPath = basePath;
    for (let i = 0; i < bloco.definicoes.length; i++) {
      bloco.definicoes[i].astPath = `${basePath}.def[${i}]`;
    }
    const saidaBase = bloco.definicoes.length > 0 ? `${basePath}.res` : basePath;
    if (bloco.saida.kind === 'decisao') {
      let currSePath = saidaBase;
      for (const caso of bloco.saida.casos) {
        caso.sePath = currSePath;
        caso.branchPath = `${currSePath}.t`;
        this.anotarCaminhos(caso.entao, caso.branchPath);
        currSePath = `${currSePath}.f`;
      }
      bloco.saida.lastSePath = bloco.saida.casos[bloco.saida.casos.length - 1]?.sePath;
      bloco.saida.elsePath = currSePath;
      this.anotarCaminhos(bloco.saida.senao, currSePath);
    }
  }

  visualParaDsl(doc: VisualFormulaDoc): string {
    const linhas: string[] = [];
    const comentario = (doc.comentarioCabecalho || '').trim();
    if (comentario) {
      for (const l of comentario.split('\n')) {
        linhas.push(`// ${l.trim()}`);
      }
    }

    const raiz = doc.blocoRaiz;
    if (raiz.definicoes.length === 0 && raiz.saida.kind === 'retornar') {
      linhas.push(this.serializarExpr(raiz.saida.expr));
      return linhas.join('\n');
    }

    linhas.push(...this.serializarBloco(raiz, 0));
    return linhas.join('\n');
  }

  // ==========================================
  // FÁBRICAS DE NÓS PADRÃO PARA EDIÇÃO VISUAL
  // ==========================================

  criarExprPadrao(kind: VisualExpr['kind'], variaveisDisponiveis: string[]): VisualExpr {
    const primeiraVar = variaveisDisponiveis[0] || 'N1';
    switch (kind) {
      case 'variavel':
        return { kind: 'variavel', nome: primeiraVar };
      case 'numero':
        return { kind: 'numero', valor: 0, porcentagem: false };
      case 'operacao':
        return {
          kind: 'operacao',
          operador: '+',
          esquerda: { kind: 'variavel', nome: primeiraVar },
          direita: { kind: 'numero', valor: 0, porcentagem: false }
        };
      case 'funcao':
        return this.criarFuncaoPadrao('MEDIA', variaveisDisponiveis);
      case 'livre':
        return { kind: 'livre', texto: primeiraVar };
    }
  }

  criarFuncaoPadrao(nome: FuncaoVisualNome, variaveisDisponiveis: string[]): VisualExpr {
    const v1 = variaveisDisponiveis[0] || 'N1';
    const v2 = variaveisDisponiveis[1] || v1;
    switch (nome) {
      case 'MEDIA_PONDERADA':
        return {
          kind: 'funcao',
          nome,
          args: [],
          pares: [
            { id: this.novoId('par'), nota: { kind: 'variavel', nome: v1 }, peso: { kind: 'numero', valor: 1, porcentagem: false } },
            { id: this.novoId('par'), nota: { kind: 'variavel', nome: v2 }, peso: { kind: 'numero', valor: 1, porcentagem: false } }
          ]
        };
      case 'SE_VAZIO':
        return {
          kind: 'funcao',
          nome,
          args: [
            { kind: 'variavel', nome: v1 },
            { kind: 'numero', valor: 0, porcentagem: false }
          ]
        };
      case 'LIMITAR':
        return {
          kind: 'funcao',
          nome,
          args: [
            { kind: 'variavel', nome: v1 },
            { kind: 'numero', valor: 0, porcentagem: false },
            { kind: 'numero', valor: 10, porcentagem: false }
          ]
        };
      case 'MEDIA_MAIORES':
        return {
          kind: 'funcao',
          nome,
          args: [
            { kind: 'numero', valor: 2, porcentagem: false },
            { kind: 'variavel', nome: v1 },
            { kind: 'variavel', nome: v2 }
          ]
        };
      case 'ARRED':
        return {
          kind: 'funcao',
          nome,
          args: [
            { kind: 'variavel', nome: v1 },
            { kind: 'numero', valor: 1, porcentagem: false }
          ]
        };
      case 'MEDIA':
      case 'SOMA':
      case 'MAIOR':
      case 'MENOR':
        return {
          kind: 'funcao',
          nome,
          args: [
            { kind: 'variavel', nome: v1 },
            { kind: 'variavel', nome: v2 }
          ]
        };
    }
  }

  criarClausulaPadrao(variaveisDisponiveis: string[], opLogico: 'E' | 'OU' = 'E'): VisualClausula {
    return {
      id: this.novoId('cl'),
      operadorLogicoAntes: opLogico,
      negada: false,
      esquerda: { kind: 'variavel', nome: variaveisDisponiveis[0] || 'N1' },
      comparador: '>=',
      direita: { kind: 'numero', valor: 6, porcentagem: false }
    };
  }

  criarDefinicaoPadrao(variaveisDisponiveis: string[], indice: number): VisualDefinicao {
    const base = 'etapa_' + (indice + 1);
    return {
      id: this.novoId('def'),
      nome: base,
      valor: this.criarFuncaoPadrao('MEDIA', variaveisDisponiveis)
    };
  }

  criarCasoSePadrao(variaveisDisponiveis: string[]): VisualCasoSe {
    return {
      id: this.novoId('se'),
      condicao: {
        negadaGlobal: false,
        clausulas: [this.criarClausulaPadrao(variaveisDisponiveis)]
      },
      entao: {
        id: this.novoId('blk'),
        definicoes: [],
        saida: {
          kind: 'retornar',
          expr: { kind: 'variavel', nome: variaveisDisponiveis[0] || 'N1' }
        }
      }
    };
  }

  criarBlocoDecisao(exprAtual: VisualExpr, variaveisDisponiveis: string[]): VisualBlock {
    return {
      id: this.novoId('blk'),
      definicoes: [],
      saida: {
        kind: 'decisao',
        casos: [
          {
            id: this.novoId('se'),
            condicao: {
              negadaGlobal: false,
              clausulas: [this.criarClausulaPadrao(variaveisDisponiveis)]
            },
            entao: {
              id: this.novoId('blk'),
              definicoes: [],
              saida: { kind: 'retornar', expr: exprAtual }
            }
          }
        ],
        senao: {
          id: this.novoId('blk'),
          definicoes: [],
          saida: { kind: 'retornar', expr: { kind: 'numero', valor: 0, porcentagem: false } }
        }
      }
    };
  }

  // ==========================================
  // AST -> MODELO VISUAL
  // ==========================================

  private astParaBloco(node: AstNode): VisualBlock {
    const definicoes: VisualDefinicao[] = [];
    let alvo = node;
    if (node.tipo === 'Bloco') {
      for (const d of node.declaracoes) {
        definicoes.push({
          id: this.novoId('def'),
          nome: d.nome,
          valor: this.astParaExpr(d.valor)
        });
      }
      alvo = node.resultado;
    }

    if (this.ehChamadaSe(alvo)) {
      const casos: VisualCasoSe[] = [];
      let cursor: AstNode = alvo;
      while (this.ehChamadaSe(cursor)) {
        casos.push({
          id: this.novoId('se'),
          condicao: this.astParaCondicao(cursor.args[0]),
          entao: this.astParaBloco(cursor.args[1])
        });
        cursor = cursor.args[2];
      }
      return {
        id: this.novoId('blk'),
        definicoes,
        saida: {
          kind: 'decisao',
          casos,
          senao: this.astParaBloco(cursor)
        }
      };
    }

    return {
      id: this.novoId('blk'),
      definicoes,
      saida: {
        kind: 'retornar',
        expr: this.astParaExpr(alvo)
      }
    };
  }

  private ehChamadaSe(node: AstNode): node is Extract<AstNode, { tipo: 'Funcao' }> {
    if (node.tipo !== 'Funcao') return false;
    const fn = node.nome.toLowerCase();
    return fn === 'se' || fn === 'if';
  }

  private astParaExpr(node: AstNode): VisualExpr {
    switch (node.tipo) {
      case 'Numero': {
        if (node.porcentagem) {
          return {
            kind: 'numero',
            valor: Number((node.valor * 100).toPrecision(12)),
            porcentagem: true
          };
        }
        return { kind: 'numero', valor: node.valor, porcentagem: false };
      }
      case 'Variavel':
        return { kind: 'variavel', nome: node.nome };
      case 'Soma':
      case 'Subtracao':
      case 'Multiplicacao':
      case 'Divisao':
        return {
          kind: 'operacao',
          operador: OP_ARIT_MAP[node.tipo],
          esquerda: this.astParaExpr(node.esquerda),
          direita: this.astParaExpr(node.direita)
        };
      case 'Funcao': {
        const fnNorm = node.nome.toLowerCase();
        if (fnNorm === 'se' || fnNorm === 'if') {
          return { kind: 'livre', texto: this.formatarAstComoDsl(node) };
        }
        const canonico = ALIAS_FUNCAO[fnNorm];
        if (!canonico) {
          return { kind: 'livre', texto: this.formatarAstComoDsl(node) };
        }
        if (canonico === 'MEDIA_PONDERADA') {
          const pares: ParPonderado[] = [];
          for (let i = 0; i < node.args.length; i += 2) {
            pares.push({
              id: this.novoId('par'),
              nota: this.astParaExpr(node.args[i]),
              peso: node.args[i + 1]
                ? this.astParaExpr(node.args[i + 1])
                : { kind: 'numero', valor: 1, porcentagem: false }
            });
          }
          return { kind: 'funcao', nome: canonico, args: [], pares };
        }
        return {
          kind: 'funcao',
          nome: canonico,
          args: node.args.map(a => this.astParaExpr(a))
        };
      }
      default:
        return { kind: 'livre', texto: this.formatarAstComoDsl(node) };
    }
  }

  private astParaCondicao(node: AstNode): VisualCondicao {
    let negadaGlobal = false;
    let alvo = node;
    if (alvo.tipo === 'LogicoNao' && (alvo.expr.tipo === 'LogicoE' || alvo.expr.tipo === 'LogicoOu')) {
      negadaGlobal = true;
      alvo = alvo.expr;
    }

    const clausulas: VisualClausula[] = [];
    const ok = this.coletarClausulas(alvo, 'E', clausulas, false);
    if (!ok || clausulas.length === 0) {
      return {
        negadaGlobal: false,
        clausulas: [],
        expressaoLivre: this.formatarAstComoDsl(node)
      };
    }
    return { negadaGlobal, clausulas };
  }

  private coletarClausulas(
    node: AstNode,
    opAntes: 'E' | 'OU',
    out: VisualClausula[],
    dentroDeE: boolean
  ): boolean {
    if (node.tipo === 'LogicoE') {
      return (
        this.coletarClausulas(node.esquerda, opAntes, out, true) &&
        this.coletarClausulas(node.direita, 'E', out, true)
      );
    }
    if (node.tipo === 'LogicoOu') {
      // (A OU B) E C tem precedência mista que não pode ser representada de forma plana sem parênteses
      if (dentroDeE) return false;
      return (
        this.coletarClausulas(node.esquerda, opAntes, out, false) &&
        this.coletarClausulas(node.direita, 'OU', out, false)
      );
    }

    let negada = false;
    let cmp: AstNode = node;
    if (cmp.tipo === 'LogicoNao') {
      negada = true;
      cmp = cmp.expr;
    }

    const op = COMPARADOR_MAP[cmp.tipo];
    if (!op || !('esquerda' in cmp) || !('direita' in cmp)) {
      return false;
    }

    out.push({
      id: this.novoId('cl'),
      operadorLogicoAntes: opAntes,
      negada,
      esquerda: this.astParaExpr(cmp.esquerda),
      comparador: op,
      direita: this.astParaExpr(cmp.direita)
    });
    return true;
  }

  // ==========================================
  // MODELO VISUAL -> DSL PORTUGOL
  // ==========================================

  private serializarBloco(bloco: VisualBlock, nivel: number): string[] {
    const ind = '  '.repeat(nivel);
    const linhas: string[] = [];

    for (const def of bloco.definicoes) {
      const nome = (def.nome || 'var').trim() || 'var';
      linhas.push(`${ind}DEFINIR ${nome} = ${this.serializarExpr(def.valor)}`);
    }

    if (bloco.saida.kind === 'retornar') {
      linhas.push(`${ind}RETORNAR ${this.serializarExpr(bloco.saida.expr)}`);
      return linhas;
    }

    const { casos, senao } = bloco.saida;
    casos.forEach((caso, idx) => {
      const prefixo = idx === 0 ? 'SE' : 'SENAO SE';
      linhas.push(`${ind}${prefixo} ${this.serializarCondicao(caso.condicao)} ENTAO`);
      linhas.push(...this.serializarBloco(caso.entao, nivel + 1));
    });
    linhas.push(`${ind}SENAO`);
    linhas.push(...this.serializarBloco(senao, nivel + 1));
    linhas.push(`${ind}FIM`);
    return linhas;
  }

  private serializarCondicao(cond: VisualCondicao): string {
    if (cond.expressaoLivre !== undefined) {
      return cond.expressaoLivre.trim() || '1 = 1';
    }
    if (!cond.clausulas || cond.clausulas.length === 0) {
      return '1 = 1';
    }
    const corpo = cond.clausulas
      .map((cl, idx) => {
        const cmp = `${this.serializarExpr(cl.esquerda)} ${cl.comparador} ${this.serializarExpr(cl.direita)}`;
        const texto = cl.negada ? `NAO (${cmp})` : cmp;
        return idx === 0 ? texto : `${cl.operadorLogicoAntes} ${texto}`;
      })
      .join(' ');
    return cond.negadaGlobal ? `NAO (${corpo})` : corpo;
  }

  serializarExpr(expr: VisualExpr, opPai?: OperadorAritmetico, ehDireita = false): string {
    switch (expr.kind) {
      case 'variavel':
        return (expr.nome || 'N1').trim() || 'N1';
      case 'numero': {
        const num = Number.isFinite(expr.valor) ? expr.valor : 0;
        return expr.porcentagem ? `${num}%` : String(num);
      }
      case 'livre':
        return (expr.texto || '0').trim() || '0';
      case 'operacao': {
        const texto = `${this.serializarExpr(expr.esquerda, expr.operador, false)} ${expr.operador} ${this.serializarExpr(expr.direita, expr.operador, true)}`;
        if (opPai && this.precisaParenteses(expr.operador, opPai, ehDireita)) {
          return `(${texto})`;
        }
        return texto;
      }
      case 'funcao': {
        if (expr.nome === 'MEDIA_PONDERADA') {
          const pares = expr.pares && expr.pares.length > 0
            ? expr.pares
            : [{ id: 'p0', nota: { kind: 'numero' as const, valor: 0, porcentagem: false }, peso: { kind: 'numero' as const, valor: 1, porcentagem: false } }];
          const argsStr = pares
            .map(p => `${this.serializarExpr(p.nota)}, ${this.serializarExpr(p.peso)}`)
            .join(', ');
          return `MEDIA_PONDERADA(${argsStr})`;
        }
        const argsStr = expr.args.map(a => this.serializarExpr(a)).join(', ');
        return `${expr.nome}(${argsStr})`;
      }
    }
  }

  private precisaParenteses(filho: OperadorAritmetico, pai: OperadorAritmetico, ehDireita: boolean): boolean {
    const prec = (op: OperadorAritmetico) => (op === '*' || op === '/' ? 2 : 1);
    const pf = prec(filho);
    const pp = prec(pai);
    if (pf < pp) return true;
    if (ehDireita && pf === pp && (pai === '-' || pai === '/')) return true;
    return false;
  }

  formatarAstComoDsl(node: AstNode, opPai?: OperadorAritmetico, ehDireita = false): string {
    switch (node.tipo) {
      case 'Numero':
        return node.porcentagem
          ? `${Number((node.valor * 100).toPrecision(12))}%`
          : String(node.valor);
      case 'Variavel':
        return node.nome;
      case 'Soma':
      case 'Subtracao':
      case 'Multiplicacao':
      case 'Divisao': {
        const op = OP_ARIT_MAP[node.tipo];
        const texto = `${this.formatarAstComoDsl(node.esquerda, op, false)} ${op} ${this.formatarAstComoDsl(node.direita, op, true)}`;
        return opPai && this.precisaParenteses(op, opPai, ehDireita) ? `(${texto})` : texto;
      }
      case 'Maior':
      case 'Menor':
      case 'MaiorIgual':
      case 'MenorIgual':
      case 'Igual':
      case 'Diferente':
        return `${this.formatarAstComoDsl(node.esquerda)} ${COMPARADOR_MAP[node.tipo]} ${this.formatarAstComoDsl(node.direita)}`;
      case 'LogicoE':
        return `${this.formatarAstComoDsl(node.esquerda)} E ${this.formatarAstComoDsl(node.direita)}`;
      case 'LogicoOu':
        return `${this.formatarAstComoDsl(node.esquerda)} OU ${this.formatarAstComoDsl(node.direita)}`;
      case 'LogicoNao':
        return `NAO (${this.formatarAstComoDsl(node.expr)})`;
      case 'Bloco': {
        const decls = node.declaracoes.map(d => `DEFINIR ${d.nome} = ${this.formatarAstComoDsl(d.valor)}`);
        return [...decls, this.formatarAstComoDsl(node.resultado)].join('\n');
      }
      case 'Funcao':
        return `${node.nome.toUpperCase()}(${node.args.map(a => this.formatarAstComoDsl(a)).join(', ')})`;
    }
  }
}
