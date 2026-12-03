import { AstNode } from '../models/visual-formula.model';

type BlockJson = Record<string, unknown>;

const ALIAS_VARIADIC: Record<string, 'MEDIA' | 'MAIOR' | 'MENOR' | 'SOMA'> = {
  media: 'MEDIA',
  max: 'MAIOR',
  maximo: 'MAIOR',
  'máximo': 'MAIOR',
  maior: 'MAIOR',
  min: 'MENOR',
  minimo: 'MENOR',
  'mínimo': 'MENOR',
  menor: 'MENOR',
  soma: 'SOMA',
  sum: 'SOMA'
};

const COMPARADOR_OP: Record<string, string> = {
  Maior: '>',
  Menor: '<',
  MaiorIgual: '>=',
  MenorIgual: '<=',
  Igual: '=',
  Diferente: '!='
};

const ARIT_OP: Record<string, string> = {
  Soma: '+',
  Subtracao: '-',
  Multiplicacao: '*',
  Divisao: '/'
};

export function extrairComentarioCabecalho(dsl: string): string {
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

function precisaParenteses(filhoTipo: string, paiOp: string, ehDireita: boolean): boolean {
  const op = ARIT_OP[filhoTipo];
  if (!op) return false;
  const prec = (o: string) => (o === '*' || o === '/' ? 2 : 1);
  const pf = prec(op);
  const pp = prec(paiOp);
  if (pf < pp) return true;
  if (ehDireita && pf === pp && (paiOp === '-' || paiOp === '/')) return true;
  return false;
}

function escaparTextoDsl(val: string): string {
  return val.replace(/\\/g, '\\\\').replace(/"/g, '\\"');
}

function formatarAstTexto(node: AstNode, paiOp?: string, ehDireita = false): string {
  switch (node.tipo) {
    case 'Numero':
      return node.porcentagem
        ? `${Number((node.valor * 100).toPrecision(12))}%`
        : String(node.valor);
    case 'Texto':
      return `"${escaparTextoDsl(node.valor)}"`;
    case 'Variavel':
      return node.nome;
    case 'Soma':
    case 'Subtracao':
    case 'Multiplicacao':
    case 'Divisao': {
      const op = ARIT_OP[node.tipo];
      const txt = `${formatarAstTexto(node.esquerda, op, false)} ${op} ${formatarAstTexto(node.direita, op, true)}`;
      return paiOp && precisaParenteses(node.tipo, paiOp, ehDireita) ? `(${txt})` : txt;
    }
    case 'Maior':
    case 'Menor':
    case 'MaiorIgual':
    case 'MenorIgual':
    case 'Igual':
    case 'Diferente':
      return `${formatarAstTexto(node.esquerda)} ${COMPARADOR_OP[node.tipo]} ${formatarAstTexto(node.direita)}`;
    case 'LogicoE':
      return `${formatarAstTexto(node.esquerda)} E ${formatarAstTexto(node.direita)}`;
    case 'LogicoOu':
      return `${formatarAstTexto(node.esquerda)} OU ${formatarAstTexto(node.direita)}`;
    case 'LogicoNao':
      return `NAO (${formatarAstTexto(node.expr)})`;
    case 'Bloco': {
      const decls = node.declaracoes.map(d => `DEFINIR ${d.nome} = ${formatarAstTexto(d.valor)}`);
      return [...decls, formatarAstTexto(node.resultado)].join('; ');
    }
    case 'Caso': {
      const ramos = node.ramos
        .map(r => `QUANDO ${formatarAstTexto(r.condicao)} ENTAO ${formatarAstTexto(r.resultado)}`)
        .join(' ');
      return `CASO ${ramos} SENAO ${formatarAstTexto(node.senao)} FIM`;
    }
    case 'Funcao':
      return `${node.nome.toUpperCase()}(${node.args.map(a => formatarAstTexto(a)).join(', ')})`;
  }
}

function ehChamadaSe(node: AstNode): node is Extract<AstNode, { tipo: 'Funcao' }> {
  if (node.tipo !== 'Funcao') return false;
  const fn = node.nome.toLowerCase();
  return fn === 'se' || fn === 'if';
}

function converterExpr(node: AstNode): BlockJson {
  switch (node.tipo) {
    case 'Numero':
      if (node.porcentagem) {
        return {
          type: 'ge_porcentagem',
          fields: { VALUE: Number((node.valor * 100).toPrecision(12)) }
        };
      }
      return { type: 'ge_numero', fields: { VALUE: node.valor } };

    case 'Texto':
      return { type: 'ge_status', fields: { VALUE: node.valor } };

    case 'Variavel':
      return { type: 'ge_variavel', fields: { NAME: node.nome } };

    case 'Soma':
    case 'Subtracao':
    case 'Multiplicacao':
    case 'Divisao':
      return {
        type: 'ge_aritmetica',
        fields: { OP: ARIT_OP[node.tipo] },
        inputs: {
          A: { block: converterExpr(node.esquerda) },
          B: { block: converterExpr(node.direita) }
        }
      };

    case 'Maior':
    case 'Menor':
    case 'MaiorIgual':
    case 'MenorIgual':
    case 'Igual':
    case 'Diferente':
      return {
        type: 'ge_comparacao',
        fields: { OP: COMPARADOR_OP[node.tipo] },
        inputs: {
          A: { block: converterExpr(node.esquerda) },
          B: { block: converterExpr(node.direita) }
        }
      };

    case 'LogicoE':
      return {
        type: 'ge_logico_bin',
        fields: { OP: 'E' },
        inputs: {
          A: { block: converterExpr(node.esquerda) },
          B: { block: converterExpr(node.direita) }
        }
      };

    case 'LogicoOu':
      return {
        type: 'ge_logico_bin',
        fields: { OP: 'OU' },
        inputs: {
          A: { block: converterExpr(node.esquerda) },
          B: { block: converterExpr(node.direita) }
        }
      };

    case 'LogicoNao':
      return {
        type: 'ge_logico_nao',
        inputs: {
          A: { block: converterExpr(node.expr) }
        }
      };

    case 'Funcao': {
      const fn = node.nome.toLowerCase();
      const variadic = ALIAS_VARIADIC[fn];
      if (variadic) {
        const inputs: Record<string, { block: BlockJson }> = {};
        node.args.forEach((arg, idx) => {
          inputs[`ARG${idx}`] = { block: converterExpr(arg) };
        });
        return {
          type: 'ge_fn_variadic',
          extraState: { count: Math.max(1, node.args.length) },
          fields: { FN: variadic },
          inputs
        };
      }

      if (fn === 'media_ponderada') {
        const count = Math.max(1, Math.floor(node.args.length / 2));
        const inputs: Record<string, { block: BlockJson }> = {};
        for (let i = 0; i < count; i++) {
          inputs[`NOTA_${i}`] = { block: converterExpr(node.args[i * 2]) };
          inputs[`PESO_${i}`] = { block: converterExpr(node.args[i * 2 + 1]) };
        }
        return {
          type: 'ge_fn_media_ponderada',
          extraState: { count },
          inputs
        };
      }

      if (fn === 'se_vazio') {
        return {
          type: 'ge_fn_se_vazio',
          inputs: {
            VAL: { block: converterExpr(node.args[0]) },
            FALLBACK: { block: converterExpr(node.args[1]) }
          }
        };
      }

      if (fn === 'limitar' || fn === 'clamp') {
        return {
          type: 'ge_fn_limitar',
          inputs: {
            VAL: { block: converterExpr(node.args[0]) },
            MIN: { block: converterExpr(node.args[1]) },
            MAX: { block: converterExpr(node.args[2]) }
          }
        };
      }

      if (fn === 'media_maiores') {
        const inputs: Record<string, { block: BlockJson }> = {
          QTD: { block: converterExpr(node.args[0]) }
        };
        const itens = node.args.slice(1);
        itens.forEach((arg, idx) => {
          inputs[`ARG${idx}`] = { block: converterExpr(arg) };
        });
        return {
          type: 'ge_fn_media_maiores',
          extraState: { count: Math.max(1, itens.length) },
          inputs
        };
      }

      if (fn === 'arred' || fn === 'round') {
        const casasNode: AstNode = node.args[1] ?? { tipo: 'Numero', valor: 0 };
        return {
          type: 'ge_fn_arred',
          inputs: {
            VAL: { block: converterExpr(node.args[0]) },
            CASAS: { block: converterExpr(casasNode) }
          }
        };
      }

      return { type: 'ge_expr_livre', fields: { CODE: formatarAstTexto(node) } };
    }

    default:
      return { type: 'ge_expr_livre', fields: { CODE: formatarAstTexto(node) } };
  }
}

function converterCadeiaStatements(node: AstNode, ehCategorica: boolean): BlockJson {
  const defs: { nome: string; valor: AstNode }[] = [];
  let alvo = node;
  if (node.tipo === 'Bloco') {
    defs.push(...node.declaracoes);
    alvo = node.resultado;
  }

  let terminal: BlockJson;
  if (ehChamadaSe(alvo)) {
    const casos: { cond: AstNode; entao: AstNode }[] = [];
    let cursor: AstNode = alvo;
    while (ehChamadaSe(cursor)) {
      casos.push({ cond: cursor.args[0], entao: cursor.args[1] });
      cursor = cursor.args[2];
    }

    const inputs: Record<string, { block: BlockJson }> = {};
    casos.forEach((caso, i) => {
      inputs[`COND${i}`] = { block: converterExpr(caso.cond) };
      inputs[`DO${i}`] = { block: converterCadeiaStatements(caso.entao, ehCategorica) };
    });
    inputs['ELSE'] = { block: converterCadeiaStatements(cursor, ehCategorica) };

    terminal = {
      type: 'ge_se_senao',
      extraState: { elseIfCount: Math.max(0, casos.length - 1) },
      inputs
    };
  } else if (alvo.tipo === 'Caso') {
    const inputs: Record<string, { block: BlockJson }> = {};
    alvo.ramos.forEach((ramo, i) => {
      inputs[`COND${i}`] = { block: converterExpr(ramo.condicao) };
      inputs[`DO${i}`] = { block: converterCadeiaStatements(ramo.resultado, ehCategorica) };
    });
    inputs['ELSE'] = { block: converterCadeiaStatements(alvo.senao, ehCategorica) };

    terminal = {
      type: 'ge_caso_quando',
      extraState: { quandoCount: Math.max(1, alvo.ramos.length) },
      inputs
    };
  } else {
    terminal = {
      type: 'ge_retornar',
      extraState: { outputType: ehCategorica ? 'CATEGORICAL' : 'NUMERIC' },
      inputs: {
        VALUE: { block: converterExpr(alvo) }
      }
    };
  }

  let cadeia: BlockJson = terminal;
  for (let i = defs.length - 1; i >= 0; i--) {
    cadeia = {
      type: 'ge_definir',
      fields: { NAME: defs[i].nome },
      inputs: {
        VALUE: { block: converterExpr(defs[i].valor) }
      },
      next: { block: cadeia }
    };
  }
  return cadeia;
}

function coletarAvisosTexto(node: AstNode, allowedOutputs: string[], warnings: string[]): void {
  switch (node.tipo) {
    case 'Texto':
      if (/[\r\n\0]/.test(node.valor)) {
        warnings.push(`O literal "${node.valor}" contém quebra de linha ou caractere de controle não representável com segurança no bloco.`);
      } else if (allowedOutputs.length > 0 && !allowedOutputs.includes(node.valor)) {
        warnings.push(`O literal "${node.valor}" não pertence ao catálogo de saídas permitidas (${allowedOutputs.join(', ')}).`);
      }
      break;
    case 'Bloco':
      node.declaracoes.forEach(d => coletarAvisosTexto(d.valor, allowedOutputs, warnings));
      coletarAvisosTexto(node.resultado, allowedOutputs, warnings);
      break;
    case 'Caso':
      node.ramos.forEach(r => {
        coletarAvisosTexto(r.condicao, allowedOutputs, warnings);
        coletarAvisosTexto(r.resultado, allowedOutputs, warnings);
      });
      coletarAvisosTexto(node.senao, allowedOutputs, warnings);
      break;
    case 'LogicoNao':
      coletarAvisosTexto(node.expr, allowedOutputs, warnings);
      break;
    case 'Funcao':
      node.args.forEach(a => coletarAvisosTexto(a, allowedOutputs, warnings));
      break;
    case 'Soma':
    case 'Subtracao':
    case 'Multiplicacao':
    case 'Divisao':
    case 'Maior':
    case 'Menor':
    case 'MaiorIgual':
    case 'MenorIgual':
    case 'Igual':
    case 'Diferente':
    case 'LogicoE':
    case 'LogicoOu':
      coletarAvisosTexto(node.esquerda, allowedOutputs, warnings);
      coletarAvisosTexto(node.direita, allowedOutputs, warnings);
      break;
    default:
      break;
  }
}

function astEhCategorica(node: AstNode): boolean {
  switch (node.tipo) {
    case 'Texto':
      return true;
    case 'Bloco':
      return astEhCategorica(node.resultado);
    case 'Caso':
      return node.ramos.some(r => astEhCategorica(r.resultado)) || astEhCategorica(node.senao);
    case 'Funcao':
      return ehChamadaSe(node) && (astEhCategorica(node.args[1]) || astEhCategorica(node.args[2]));
    default:
      return false;
  }
}

export function astParaEstadoBlocklyComAvisos(
  ast: AstNode,
  allowedOutputs: string[] = [],
  outputType?: 'NUMERIC' | 'CATEGORICAL'
): { state: Record<string, unknown>; warnings: string[] } {
  const warnings: string[] = [];
  coletarAvisosTexto(ast, allowedOutputs, warnings);
  return {
    state: astParaEstadoBlockly(ast, outputType),
    warnings
  };
}

export function astParaEstadoBlockly(
  ast: AstNode,
  outputType?: 'NUMERIC' | 'CATEGORICAL'
): Record<string, unknown> {
  const ehCategorica = outputType ? outputType === 'CATEGORICAL' : astEhCategorica(ast);
  return {
    blocks: {
      languageVersion: 0,
      blocks: [
        {
          type: ehCategorica ? 'ge_formula_root_categorica' : 'ge_formula_root',
          x: 24,
          y: 24,
          next: {
            block: converterCadeiaStatements(ast, ehCategorica)
          }
        }
      ]
    }
  };
}
