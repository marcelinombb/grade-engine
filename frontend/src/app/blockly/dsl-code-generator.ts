import * as Blockly from 'blockly';

const ORDER_ATOMIC = 0;
const ORDER_MULTIPLICATIVE = 1;
const ORDER_ADDITIVE = 2;
const ORDER_COMPARISON = 3;
const ORDER_NOT = 4;
const ORDER_AND = 5;
const ORDER_OR = 6;
const ORDER_NONE = 99;

function wrapIfNeeded(code: string, order: number, parentOrder: number): string {
  return order > parentOrder ? `(${code})` : code;
}

function escaparTextoDsl(val: string): string {
  return val.replace(/\\/g, '\\\\').replace(/"/g, '\\"');
}

function evalValue(block: Blockly.Block | null, parentOrder: number): string {
  if (!block) return '0';

  switch (block.type) {
    case 'ge_variavel': {
      const name = ((block.getFieldValue('NAME') as string) || 'N1').trim() || 'N1';
      return wrapIfNeeded(name, ORDER_ATOMIC, parentOrder);
    }
    case 'ge_numero': {
      const val = Number(block.getFieldValue('VALUE') ?? 0);
      return wrapIfNeeded(String(Number.isFinite(val) ? val : 0), ORDER_ATOMIC, parentOrder);
    }
    case 'ge_status': {
      const val = String(block.getFieldValue('VALUE') ?? '');
      return wrapIfNeeded(`"${escaparTextoDsl(val)}"`, ORDER_ATOMIC, parentOrder);
    }
    case 'ge_porcentagem': {
      const val = Number(block.getFieldValue('VALUE') ?? 0);
      return wrapIfNeeded(`${Number.isFinite(val) ? val : 0}%`, ORDER_ATOMIC, parentOrder);
    }
    case 'ge_expr_livre': {
      const code = ((block.getFieldValue('CODE') as string) || '0').trim() || '0';
      return wrapIfNeeded(code, ORDER_NONE, parentOrder);
    }
    case 'ge_aritmetica': {
      const op = (block.getFieldValue('OP') as string) || '+';
      const leftBlock = block.getInputTargetBlock('A');
      const rightBlock = block.getInputTargetBlock('B');

      if (op === '+' || op === '-') {
        const left = evalValue(leftBlock, ORDER_ADDITIVE);
        const rightOrder = op === '-' ? ORDER_MULTIPLICATIVE : ORDER_ADDITIVE;
        const right = evalValue(rightBlock, rightOrder);
        return wrapIfNeeded(`${left} ${op} ${right}`, ORDER_ADDITIVE, parentOrder);
      }

      const left = evalValue(leftBlock, ORDER_MULTIPLICATIVE);
      const rightOrder = op === '/' ? ORDER_ATOMIC : ORDER_MULTIPLICATIVE;
      const right = evalValue(rightBlock, rightOrder);
      return wrapIfNeeded(`${left} ${op} ${right}`, ORDER_MULTIPLICATIVE, parentOrder);
    }
    case 'ge_comparacao': {
      const op = (block.getFieldValue('OP') as string) || '>=';
      const left = evalValue(block.getInputTargetBlock('A'), ORDER_ADDITIVE);
      const right = evalValue(block.getInputTargetBlock('B'), ORDER_ADDITIVE);
      return wrapIfNeeded(`${left} ${op} ${right}`, ORDER_COMPARISON, parentOrder);
    }
    case 'ge_logico_bin': {
      const op = (block.getFieldValue('OP') as string) || 'E';
      const order = op === 'E' ? ORDER_AND : ORDER_OR;
      const left = evalValue(block.getInputTargetBlock('A'), order);
      const right = evalValue(block.getInputTargetBlock('B'), order);
      return wrapIfNeeded(`${left} ${op} ${right}`, order, parentOrder);
    }
    case 'ge_logico_nao': {
      const inner = evalValue(block.getInputTargetBlock('A'), ORDER_NONE);
      return wrapIfNeeded(`NAO (${inner})`, ORDER_NOT, parentOrder);
    }
    case 'ge_fn_variadic': {
      const fn = (block.getFieldValue('FN') as string) || 'MEDIA';
      const args: string[] = [];
      for (let i = 0; block.getInput(`ARG${i}`); i++) {
        args.push(evalValue(block.getInputTargetBlock(`ARG${i}`), ORDER_NONE));
      }
      return `${fn}(${args.join(', ')})`;
    }
    case 'ge_fn_media_ponderada': {
      const args: string[] = [];
      for (let i = 0; block.getInput(`NOTA_${i}`); i++) {
        args.push(evalValue(block.getInputTargetBlock(`NOTA_${i}`), ORDER_NONE));
        args.push(evalValue(block.getInputTargetBlock(`PESO_${i}`), ORDER_NONE));
      }
      return `MEDIA_PONDERADA(${args.join(', ')})`;
    }
    case 'ge_fn_se_vazio': {
      const val = evalValue(block.getInputTargetBlock('VAL'), ORDER_NONE);
      const fb = evalValue(block.getInputTargetBlock('FALLBACK'), ORDER_NONE);
      return `SE_VAZIO(${val}, ${fb})`;
    }
    case 'ge_fn_limitar': {
      const val = evalValue(block.getInputTargetBlock('VAL'), ORDER_NONE);
      const min = evalValue(block.getInputTargetBlock('MIN'), ORDER_NONE);
      const max = evalValue(block.getInputTargetBlock('MAX'), ORDER_NONE);
      return `LIMITAR(${val}, ${min}, ${max})`;
    }
    case 'ge_fn_media_maiores': {
      const qtd = evalValue(block.getInputTargetBlock('QTD'), ORDER_NONE);
      const args: string[] = [qtd];
      for (let i = 0; block.getInput(`ARG${i}`); i++) {
        args.push(evalValue(block.getInputTargetBlock(`ARG${i}`), ORDER_NONE));
      }
      return `MEDIA_MAIORES(${args.join(', ')})`;
    }
    case 'ge_fn_arred': {
      const val = evalValue(block.getInputTargetBlock('VAL'), ORDER_NONE);
      const casas = evalValue(block.getInputTargetBlock('CASAS'), ORDER_NONE);
      return `ARRED(${val}, ${casas})`;
    }
    default:
      return '0';
  }
}

function collectStatements(first: Blockly.Block | null): Blockly.Block[] {
  const list: Blockly.Block[] = [];
  let curr = first;
  while (curr) {
    list.push(curr);
    curr = curr.getNextBlock();
  }
  return list;
}

function serializeStatements(first: Blockly.Block | null, indentLevel: number): string[] {
  const ind = '  '.repeat(indentLevel);
  const stmts = collectStatements(first);
  if (stmts.length === 0) {
    return [`${ind}RETORNAR 0`];
  }

  const lines: string[] = [];
  for (const blk of stmts) {
    if (blk.type === 'ge_definir') {
      const name = ((blk.getFieldValue('NAME') as string) || 'var').trim() || 'var';
      const val = evalValue(blk.getInputTargetBlock('VALUE'), ORDER_NONE);
      lines.push(`${ind}DEFINIR ${name} = ${val}`);
    } else if (blk.type === 'ge_retornar') {
      const val = evalValue(blk.getInputTargetBlock('VALUE'), ORDER_NONE);
      lines.push(`${ind}RETORNAR ${val}`);
      break;
    } else if (blk.type === 'ge_se_senao') {
      const extraIfs = countElseIfs(blk);
      for (let i = 0; i <= extraIfs; i++) {
        const kw = i === 0 ? 'SE' : 'SENAO SE';
        const cond = evalValue(blk.getInputTargetBlock(`COND${i}`), ORDER_NONE);
        const condStr = blk.getInputTargetBlock(`COND${i}`) ? cond : '1 = 1';
        lines.push(`${ind}${kw} ${condStr} ENTAO`);
        lines.push(...serializeStatements(blk.getInputTargetBlock(`DO${i}`), indentLevel + 1));
      }
      lines.push(`${ind}SENAO`);
      lines.push(...serializeStatements(blk.getInputTargetBlock('ELSE'), indentLevel + 1));
      lines.push(`${ind}FIM`);
      break;
    } else if (blk.type === 'ge_caso_quando') {
      const totalQuando = Math.max(1, countQuandoBranches(blk));
      lines.push(`${ind}CASO`);
      for (let i = 0; i < totalQuando; i++) {
        const cond = evalValue(blk.getInputTargetBlock(`COND${i}`), ORDER_NONE);
        const condStr = blk.getInputTargetBlock(`COND${i}`) ? cond : '1 = 1';
        lines.push(`${ind}  QUANDO ${condStr} ENTAO`);
        lines.push(...serializeStatements(blk.getInputTargetBlock(`DO${i}`), indentLevel + 2));
      }
      lines.push(`${ind}  SENAO`);
      lines.push(...serializeStatements(blk.getInputTargetBlock('ELSE'), indentLevel + 2));
      lines.push(`${ind}FIM`);
      break;
    }
  }
  return lines;
}

function countElseIfs(blk: Blockly.Block): number {
  let i = 0;
  while (blk.getInput(`COND${i + 1}`)) {
    i++;
  }
  return i;
}

function countQuandoBranches(blk: Blockly.Block): number {
  let i = 0;
  while (blk.getInput(`COND${i}`)) {
    i++;
  }
  return i;
}

export function gerarDslDoWorkspace(workspace: Blockly.Workspace, comentarioCabecalho = ''): string {
  const topBlocks = workspace.getTopBlocks(true);
  if (topBlocks.length === 0) return '';

  const isRoot = (b: Blockly.Block) => b.type === 'ge_formula_root' || b.type === 'ge_formula_root_categorica';
  const root =
    topBlocks.find(b => isRoot(b) && b.getNextBlock() !== null) ||
    topBlocks.find(isRoot);
  const firstStmt = root ? root.getNextBlock() : topBlocks[0];
  if (!firstStmt) return '';

  const headerLines = (comentarioCabecalho || '')
    .trim()
    .split('\n')
    .filter(l => l.trim().length > 0)
    .map(l => `// ${l.trim()}`);

  // Se for apenas um ge_retornar na raiz (sem DEFINIR ou SE), gera expressão em uma linha
  if (firstStmt.type === 'ge_retornar' && !firstStmt.getNextBlock()) {
    const expr = evalValue(firstStmt.getInputTargetBlock('VALUE'), ORDER_NONE);
    return [...headerLines, expr].join('\n');
  }

  // Se for um bloco de valor solto no workspace (usuário arrastou direto um bloco arredondado)
  if (firstStmt.outputConnection) {
    const expr = evalValue(firstStmt, ORDER_NONE);
    return [...headerLines, expr].join('\n');
  }

  const bodyLines = serializeStatements(firstStmt, 0);
  return [...headerLines, ...bodyLines].join('\n');
}
