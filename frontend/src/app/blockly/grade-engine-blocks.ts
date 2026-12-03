import * as Blockly from 'blockly';

let registrado = false;

export interface WorkspaceOutputConfig {
  outputType: 'NUMERIC' | 'CATEGORICAL';
  allowedOutputs: string[];
}

const workspaceConfigs = new WeakMap<Blockly.Workspace, WorkspaceOutputConfig>();

export function definirConfigWorkspace(
  workspace: Blockly.Workspace | null | undefined,
  outputType: 'NUMERIC' | 'CATEGORICAL',
  allowedOutputs: string[] = []
): void {
  if (!workspace) return;
  workspaceConfigs.set(workspace, {
    outputType: outputType === 'CATEGORICAL' ? 'CATEGORICAL' : 'NUMERIC',
    allowedOutputs: (allowedOutputs || []).filter(Boolean)
  });
}

function obterConfigWorkspace(workspace: Blockly.Workspace | null | undefined): WorkspaceOutputConfig {
  if (!workspace) {
    return { outputType: 'NUMERIC', allowedOutputs: [] };
  }
  const direta = workspaceConfigs.get(workspace);
  if (direta) return direta;
  const target = (workspace as unknown as { targetWorkspace?: Blockly.Workspace }).targetWorkspace;
  if (target) {
    return workspaceConfigs.get(target) ?? { outputType: 'NUMERIC', allowedOutputs: [] };
  }
  return { outputType: 'NUMERIC', allowedOutputs: [] };
}

function criarPillSvg(texto: string, largura: number, variante: 'add' | 'remove'): string {
  const fill = variante === 'add' ? 'rgba(255,255,255,0.16)' : 'rgba(255,255,255,0.10)';
  const safeText = texto.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
  return (
    'data:image/svg+xml;utf8,' +
    encodeURIComponent(
      `<svg xmlns="http://www.w3.org/2000/svg" width="${largura}" height="20" viewBox="0 0 ${largura} 20">` +
        `<rect x="0.5" y="0.5" width="${largura - 1}" height="19" rx="10" fill="${fill}" stroke="rgba(255,255,255,0.28)" stroke-width="1"/>` +
        `<text x="${largura / 2}" y="13.5" text-anchor="middle" fill="#ffffff" font-family="system-ui, sans-serif" font-size="11" font-weight="600">${safeText}</text>` +
      '</svg>'
    )
  );
}

interface SeSenaoBlock extends Blockly.Block {
  elseIfCount_?: number;
  updateShape_?: () => void;
}

interface CasoQuandoBlock extends Blockly.Block {
  quandoCount_?: number;
  updateShape_?: () => void;
}

interface CountBlock extends Blockly.Block {
  itemCount_?: number;
  updateShape_?: () => void;
}

export function criarTemaGradeEngine(): Blockly.Theme {
  const existente = Blockly.registry.getObject(Blockly.registry.Type.THEME, 'gradeEngineDark');
  if (existente) {
    return existente as Blockly.Theme;
  }
  return Blockly.Theme.defineTheme('gradeEngineDark', {
    name: 'gradeEngineDark',
    base: Blockly.Themes.Zelos,
    startHats: true,
    componentStyles: {
      workspaceBackgroundColour: '#0d141b',
      toolboxBackgroundColour: '#111a22',
      toolboxForegroundColour: '#dce6ee',
      flyoutBackgroundColour: '#15202a',
      flyoutForegroundColour: '#dce6ee',
      flyoutOpacity: 0.98,
      scrollbarColour: '#2d3f50',
      insertionMarkerColour: '#2dd4bf',
      insertionMarkerOpacity: 0.45,
      cursorColour: '#2dd4bf'
    }
  });
}

function criarPillBotao(
  texto: string,
  largura: number,
  variante: 'add' | 'remove',
  aoClicar: (block: Blockly.Block) => void
): Blockly.FieldImage {
  return new Blockly.FieldImage(criarPillSvg(texto, largura, variante), largura, 20, texto, (field: Blockly.FieldImage) => {
    const block = field.getSourceBlock();
    if (!block || block.isInFlyout) return;
    aoClicar(block);
  });
}

function semEventos(fn: () => void): void {
  const wasEnabled = Blockly.Events.isEnabled();
  if (wasEnabled) Blockly.Events.disable();
  try {
    fn();
  } finally {
    if (wasEnabled) Blockly.Events.enable();
  }
}

function aplicarMutacao(blk: Blockly.Block, mutar: () => void): void {
  const b = blk as Blockly.Block & { saveExtraState?: () => unknown; updateShape_?: () => void };
  const existingGroup = Blockly.Events.getGroup();
  if (!existingGroup) {
    Blockly.Events.setGroup(true);
  }
  try {
    const oldState = b.saveExtraState ? JSON.stringify(b.saveExtraState()) : null;
    mutar();
    b.updateShape_?.();
    const newState = b.saveExtraState ? JSON.stringify(b.saveExtraState()) : null;
    if (Blockly.Events.isEnabled() && oldState !== newState) {
      Blockly.Events.fire(new Blockly.Events.BlockChange(blk, 'mutation', null, oldState, newState));
    }
  } finally {
    if (!existingGroup) {
      Blockly.Events.setGroup(false);
    }
  }
}

export function registrarBlocosGradeEngine(): void {
  if (registrado) return;
  registrado = true;

  Blockly.common.defineBlocksWithJsonArray([
    {
      type: 'ge_formula_root',
      message0: 'Σ  Fórmula de Cálculo',
      nextStatement: 'Stmt',
      colour: '#8f6720',
      tooltip: 'Início da regra de cálculo de nota (retorno numérico)'
    },
    {
      type: 'ge_formula_root_categorica',
      message0: '⚑  Fórmula de Situação',
      nextStatement: 'Stmt',
      colour: '#7c3aed',
      tooltip: 'Início da regra de situação/conceito (retorno sempre categórico/textual)'
    },
    {
      type: 'ge_definir',
      message0: 'DEFINIR %1 = %2',
      args0: [
        { type: 'field_input', name: 'NAME', text: 'media_parcial' },
        { type: 'input_value', name: 'VALUE', check: 'Number' }
      ],
      inputsInline: true,
      previousStatement: 'Stmt',
      nextStatement: 'Stmt',
      colour: '#1e5684',
      tooltip: 'Cria uma variável intermediária reutilizável'
    },
    {
      type: 'ge_variavel',
      message0: '%1',
      args0: [{ type: 'field_input', name: 'NAME', text: 'N1' }],
      output: 'Number',
      colour: '#9a5024',
      tooltip: 'Variável de entrada (Schema) ou etapa DEFINIR'
    },
    {
      type: 'ge_numero',
      message0: '%1',
      args0: [{ type: 'field_number', name: 'VALUE', value: 0 }],
      output: 'Number',
      colour: '#1e6650',
      tooltip: 'Valor numérico'
    },
    {
      type: 'ge_porcentagem',
      message0: '%1 %%',
      args0: [{ type: 'field_number', name: 'VALUE', value: 30 }],
      output: 'Number',
      colour: '#1e6650',
      tooltip: 'Porcentagem literal (ex: 30% = 0.30)'
    },
    {
      type: 'ge_aritmetica',
      message0: '%1 %2 %3',
      args0: [
        { type: 'input_value', name: 'A', check: 'Number' },
        {
          type: 'field_dropdown',
          name: 'OP',
          options: [
            ['+', '+'],
            ['-', '-'],
            ['×', '*'],
            ['÷', '/']
          ]
        },
        { type: 'input_value', name: 'B', check: 'Number' }
      ],
      inputsInline: true,
      output: 'Number',
      colour: '#235e4a',
      tooltip: 'Operação aritmética'
    },
    {
      type: 'ge_comparacao',
      message0: '%1 %2 %3',
      args0: [
        { type: 'input_value', name: 'A', check: 'Number' },
        {
          type: 'field_dropdown',
          name: 'OP',
          options: [
            ['>=', '>='],
            ['<=', '<='],
            ['>', '>'],
            ['<', '<'],
            ['=', '='],
            ['!=', '!=']
          ]
        },
        { type: 'input_value', name: 'B', check: 'Number' }
      ],
      inputsInline: true,
      output: 'Boolean',
      colour: '#1e5f74',
      tooltip: 'Comparação lógica entre dois valores'
    },
    {
      type: 'ge_logico_bin',
      message0: '%1 %2 %3',
      args0: [
        { type: 'input_value', name: 'A', check: 'Boolean' },
        {
          type: 'field_dropdown',
          name: 'OP',
          options: [
            ['E', 'E'],
            ['OU', 'OU']
          ]
        },
        { type: 'input_value', name: 'B', check: 'Boolean' }
      ],
      inputsInline: true,
      output: 'Boolean',
      colour: '#1e5f74',
      tooltip: 'Combina duas condições (E / OU)'
    },
    {
      type: 'ge_logico_nao',
      message0: 'NAO %1',
      args0: [{ type: 'input_value', name: 'A', check: 'Boolean' }],
      inputsInline: true,
      output: 'Boolean',
      colour: '#1e5f74',
      tooltip: 'Inverte uma condição lógica'
    },
    {
      type: 'ge_fn_se_vazio',
      message0: 'Se vazio %1 usar %2',
      args0: [
        { type: 'input_value', name: 'VAL', check: 'Number' },
        { type: 'input_value', name: 'FALLBACK', check: 'Number' }
      ],
      inputsInline: true,
      output: 'Number',
      colour: '#673b7d',
      tooltip: 'SE_VAZIO(valor, padrao): evita erro caso uma prova opcional não seja informada'
    },
    {
      type: 'ge_fn_limitar',
      message0: 'Limitar %1 entre %2 e %3',
      args0: [
        { type: 'input_value', name: 'VAL', check: 'Number' },
        { type: 'input_value', name: 'MIN', check: 'Number' },
        { type: 'input_value', name: 'MAX', check: 'Number' }
      ],
      inputsInline: true,
      output: 'Number',
      colour: '#673b7d',
      tooltip: 'LIMITAR(valor, min, max): garante piso e teto da nota'
    },
    {
      type: 'ge_fn_arred',
      message0: 'Arredondar %1 para %2 casas',
      args0: [
        { type: 'input_value', name: 'VAL', check: 'Number' },
        { type: 'input_value', name: 'CASAS', check: 'Number' }
      ],
      inputsInline: true,
      output: 'Number',
      colour: '#673b7d',
      tooltip: 'ARRED(valor, casas): arredondamento formal'
    },
    {
      type: 'ge_expr_livre',
      message0: 'Expr %1',
      args0: [{ type: 'field_input', name: 'CODE', text: '0' }],
      output: 'Number',
      colour: '#475569',
      tooltip: 'Expressão DSL livre'
    }
  ]);

  Blockly.Blocks['ge_retornar'] = {
    init(this: Blockly.Block & { outputType_?: 'NUMERIC' | 'CATEGORICAL' }) {
      const cfg = obterConfigWorkspace(this.workspace);
      this.outputType_ = cfg.outputType;
      this.setColour('#116964');
      this.setPreviousStatement(true, 'Stmt');
      this.setInputsInline(true);
      this.setTooltip('Devolve o resultado final deste bloco');
      this.appendValueInput('VALUE')
        .setCheck(this.outputType_ === 'CATEGORICAL' ? 'String' : 'Number')
        .appendField('RETORNAR');
    },
    saveExtraState(this: Blockly.Block & { outputType_?: 'NUMERIC' | 'CATEGORICAL' }) {
      return { outputType: this.outputType_ ?? 'NUMERIC' };
    },
    loadExtraState(this: Blockly.Block & { outputType_?: 'NUMERIC' | 'CATEGORICAL' }, state: { outputType?: 'NUMERIC' | 'CATEGORICAL' }) {
      this.outputType_ = state?.outputType === 'CATEGORICAL' ? 'CATEGORICAL' : 'NUMERIC';
      this.getInput('VALUE')?.setCheck(this.outputType_ === 'CATEGORICAL' ? 'String' : 'Number');
    }
  };

  Blockly.Blocks['ge_status'] = {
    init(this: Blockly.Block) {
      const cfg = obterConfigWorkspace(this.workspace);
      this.setOutput(true, 'String');
      this.setInputsInline(true);
      this.setColour('#7c3aed');
      this.setTooltip('Status ou conceito textual retornado pela fórmula categórica');
      const body = this.appendDummyInput('BODY').appendField('Status');
      if (cfg.allowedOutputs.length > 0) {
        const opcoes: [string, string][] = cfg.allowedOutputs.map(item => [item, item]);
        body.appendField(new Blockly.FieldDropdown(opcoes), 'VALUE');
      } else {
        body.appendField(new Blockly.FieldTextInput('APROVADO'), 'VALUE');
      }
    }
  };

  // Bloco dinâmico: SE / SENAO SE* / SENAO
  Blockly.Blocks['ge_se_senao'] = {
    init(this: SeSenaoBlock) {
      this.elseIfCount_ = 0;
      this.setColour('#4a3f8c');
      this.setPreviousStatement(true, 'Stmt');
      this.setTooltip('Estrutura condicional SE ... ENTAO ... SENAO SE ... SENAO ... FIM');
      this.updateShape_!();
    },
    saveExtraState(this: SeSenaoBlock) {
      return { elseIfCount: this.elseIfCount_ ?? 0 };
    },
    loadExtraState(this: SeSenaoBlock, state: { elseIfCount?: number }) {
      this.elseIfCount_ = Math.max(0, Number(state?.elseIfCount ?? 0));
      this.updateShape_!();
    },
    updateShape_(this: SeSenaoBlock) {
      const targetElseIf = this.elseIfCount_ ?? 0;

      // Desconecta apenas ramos que estão sendo removidos (permite Undo reconectá-los)
      for (let i = targetElseIf + 1; ; i++) {
        const ci = this.getInput(`COND${i}`);
        const di = this.getInput(`DO${i}`);
        if (!ci && !di) break;
        if (ci?.connection?.targetConnection) ci.connection.disconnect();
        if (di?.connection?.targetConnection) di.connection.disconnect();
      }

      // Salva conexões preservadas antes de reconstruir os inputs
      const condConns: (Blockly.Connection | null)[] = [];
      const doConns: (Blockly.Connection | null)[] = [];
      for (let i = 0; i <= targetElseIf; i++) {
        const ci = this.getInput(`COND${i}`);
        const di = this.getInput(`DO${i}`);
        if (ci) condConns[i] = ci.connection?.targetConnection ?? null;
        if (di) doConns[i] = di.connection?.targetConnection ?? null;
      }
      const elseConn = this.getInput('ELSE')?.connection?.targetConnection ?? null;

      semEventos(() => {
        while (this.inputList.length > 0) {
          this.removeInput(this.inputList[0].name, true);
        }

        this.appendValueInput('COND0').setCheck('Boolean').appendField('SE');
        this.appendStatementInput('DO0').setCheck('Stmt').appendField('ENTÃO');

        for (let i = 1; i <= targetElseIf; i++) {
          this.appendValueInput(`COND${i}`).setCheck('Boolean').appendField('SENÃO SE');
          this.appendStatementInput(`DO${i}`).setCheck('Stmt').appendField('ENTÃO');
        }

        this.appendStatementInput('ELSE').setCheck('Stmt').appendField('SENÃO');

        const ctrl = this.appendDummyInput('CTRL');
        ctrl.appendField(
          criarPillBotao('+ Condição', 82, 'add', (blk: Blockly.Block) => {
            aplicarMutacao(blk, () => {
              const b = blk as SeSenaoBlock;
              b.elseIfCount_ = (b.elseIfCount_ ?? 0) + 1;
            });
          })
        );
        if (targetElseIf > 0) {
          ctrl.appendField(
            criarPillBotao('− Remover ramo', 106, 'remove', (blk: Blockly.Block) => {
              aplicarMutacao(blk, () => {
                const b = blk as SeSenaoBlock;
                b.elseIfCount_ = Math.max(0, (b.elseIfCount_ ?? 0) - 1);
              });
            })
          );
        }

        // Restaura conexões preservadas
        for (let i = 0; i <= targetElseIf; i++) {
          const ci = this.getInput(`COND${i}`)?.connection;
          if (ci && condConns[i]) ci.connect(condConns[i]!);
          const di = this.getInput(`DO${i}`)?.connection;
          if (di && doConns[i]) di.connect(doConns[i]!);
        }
        const ei = this.getInput('ELSE')?.connection;
        if (ei && elseConn) ei.connect(elseConn);
      });
    }
  };

  // Bloco dinâmico: CASO / QUANDO+ / SENAO
  Blockly.Blocks['ge_caso_quando'] = {
    init(this: CasoQuandoBlock) {
      this.quandoCount_ = 2;
      this.setColour('#4a3f8c');
      this.setPreviousStatement(true, 'Stmt');
      this.setTooltip('Tabela de decisão CASO ... QUANDO ... ENTAO ... SENAO ... FIM');
      this.updateShape_!();
    },
    saveExtraState(this: CasoQuandoBlock) {
      return { quandoCount: this.quandoCount_ ?? 2 };
    },
    loadExtraState(this: CasoQuandoBlock, state: { quandoCount?: number }) {
      this.quandoCount_ = Math.max(1, Number(state?.quandoCount ?? 2));
      this.updateShape_!();
    },
    updateShape_(this: CasoQuandoBlock) {
      const targetQuando = Math.max(1, this.quandoCount_ ?? 2);

      for (let i = targetQuando; ; i++) {
        const ci = this.getInput(`COND${i}`);
        const di = this.getInput(`DO${i}`);
        if (!ci && !di) break;
        if (ci?.connection?.targetConnection) ci.connection.disconnect();
        if (di?.connection?.targetConnection) di.connection.disconnect();
      }

      const condConns: (Blockly.Connection | null)[] = [];
      const doConns: (Blockly.Connection | null)[] = [];
      for (let i = 0; i < targetQuando; i++) {
        const ci = this.getInput(`COND${i}`);
        const di = this.getInput(`DO${i}`);
        if (ci) condConns[i] = ci.connection?.targetConnection ?? null;
        if (di) doConns[i] = di.connection?.targetConnection ?? null;
      }
      const elseConn = this.getInput('ELSE')?.connection?.targetConnection ?? null;

      semEventos(() => {
        while (this.inputList.length > 0) {
          this.removeInput(this.inputList[0].name, true);
        }

        this.appendDummyInput('HDR').appendField('CASO');
        for (let i = 0; i < targetQuando; i++) {
          this.appendValueInput(`COND${i}`).setCheck('Boolean').appendField('QUANDO');
          this.appendStatementInput(`DO${i}`).setCheck('Stmt').appendField('ENTÃO');
        }
        this.appendStatementInput('ELSE').setCheck('Stmt').appendField('SENÃO');

        const ctrl = this.appendDummyInput('CTRL');
        ctrl.appendField(
          criarPillBotao('+ Quando', 78, 'add', (blk: Blockly.Block) => {
            aplicarMutacao(blk, () => {
              const b = blk as CasoQuandoBlock;
              b.quandoCount_ = Math.max(1, b.quandoCount_ ?? 2) + 1;
            });
          })
        );
        if (targetQuando > 1) {
          ctrl.appendField(
            criarPillBotao('− Remover quando', 118, 'remove', (blk: Blockly.Block) => {
              aplicarMutacao(blk, () => {
                const b = blk as CasoQuandoBlock;
                b.quandoCount_ = Math.max(1, (b.quandoCount_ ?? 2) - 1);
              });
            })
          );
        }

        for (let i = 0; i < targetQuando; i++) {
          const ci = this.getInput(`COND${i}`)?.connection;
          if (ci && condConns[i]) ci.connect(condConns[i]!);
          const di = this.getInput(`DO${i}`)?.connection;
          if (di && doConns[i]) di.connect(doConns[i]!);
        }
        const ei = this.getInput('ELSE')?.connection;
        if (ei && elseConn) ei.connect(elseConn);
      });
    }
  };

  // Bloco variádico: MEDIA / MAIOR / MENOR / SOMA
  Blockly.Blocks['ge_fn_variadic'] = {
    init(this: CountBlock) {
      this.itemCount_ = 2;
      this.setOutput(true, 'Number');
      this.setInputsInline(true);
      this.setColour('#673b7d');
      this.setTooltip('Função agregadora com quantidade flexível de termos');
      this.updateShape_!();
    },
    saveExtraState(this: CountBlock) {
      return { count: this.itemCount_ ?? 2 };
    },
    loadExtraState(this: CountBlock, state: { count?: number }) {
      this.itemCount_ = Math.max(1, Number(state?.count ?? 2));
      this.updateShape_!();
    },
    updateShape_(this: CountBlock) {
      const fnAtual = (this.getFieldValue('FN') as string) || 'MEDIA';
      const count = Math.max(1, this.itemCount_ ?? 2);

      for (let i = count; ; i++) {
        const inp = this.getInput(`ARG${i}`);
        if (!inp) break;
        if (inp.connection?.targetConnection) inp.connection.disconnect();
      }

      const conns: (Blockly.Connection | null)[] = [];
      for (let i = 0; i < count; i++) {
        const inp = this.getInput(`ARG${i}`);
        if (inp) conns[i] = inp.connection?.targetConnection ?? null;
      }

      semEventos(() => {
        while (this.inputList.length > 0) {
          this.removeInput(this.inputList[0].name, true);
        }

        const head = this.appendValueInput('ARG0').setCheck('Number');
        head.appendField(
          new Blockly.FieldDropdown([
            ['Média de', 'MEDIA'],
            ['Maior de', 'MAIOR'],
            ['Menor de', 'MENOR'],
            ['Soma de', 'SOMA']
          ]),
          'FN'
        );
        this.setFieldValue(fnAtual, 'FN');

        for (let i = 1; i < count; i++) {
          this.appendValueInput(`ARG${i}`).setCheck('Number').appendField(',');
        }

        const ctrl = this.appendDummyInput('CTRL');
        ctrl.appendField(
          criarPillBotao('+ Termo', 64, 'add', (blk: Blockly.Block) => {
            aplicarMutacao(blk, () => {
              const b = blk as CountBlock;
              b.itemCount_ = (b.itemCount_ ?? 2) + 1;
            });
          })
        );
        if (count > 1) {
          ctrl.appendField(
            criarPillBotao('−', 26, 'remove', (blk: Blockly.Block) => {
              aplicarMutacao(blk, () => {
                const b = blk as CountBlock;
                b.itemCount_ = Math.max(1, (b.itemCount_ ?? 2) - 1);
              });
            })
          );
        }

        for (let i = 0; i < count; i++) {
          const inp = this.getInput(`ARG${i}`)?.connection;
          if (inp && conns[i]) inp.connect(conns[i]!);
        }
      });
    }
  };

  // Bloco variádico: MEDIA_PONDERADA(n1, p1, ...)
  Blockly.Blocks['ge_fn_media_ponderada'] = {
    init(this: CountBlock) {
      this.itemCount_ = 2;
      this.setOutput(true, 'Number');
      this.setInputsInline(true);
      this.setColour('#673b7d');
      this.setTooltip('MEDIA_PONDERADA(nota1, peso1, nota2, peso2, ...)');
      this.updateShape_!();
    },
    saveExtraState(this: CountBlock) {
      return { count: this.itemCount_ ?? 2 };
    },
    loadExtraState(this: CountBlock, state: { count?: number }) {
      this.itemCount_ = Math.max(1, Number(state?.count ?? 2));
      this.updateShape_!();
    },
    updateShape_(this: CountBlock) {
      const count = Math.max(1, this.itemCount_ ?? 2);

      for (let i = count; ; i++) {
        const ni = this.getInput(`NOTA_${i}`);
        const pi = this.getInput(`PESO_${i}`);
        if (!ni && !pi) break;
        if (ni?.connection?.targetConnection) ni.connection.disconnect();
        if (pi?.connection?.targetConnection) pi.connection.disconnect();
      }

      const notas: (Blockly.Connection | null)[] = [];
      const pesos: (Blockly.Connection | null)[] = [];
      for (let i = 0; i < count; i++) {
        notas[i] = this.getInput(`NOTA_${i}`)?.connection?.targetConnection ?? null;
        pesos[i] = this.getInput(`PESO_${i}`)?.connection?.targetConnection ?? null;
      }

      semEventos(() => {
        while (this.inputList.length > 0) {
          this.removeInput(this.inputList[0].name, true);
        }

        const head = this.appendDummyInput('HEAD').appendField('Média Ponderada');
        head.appendField(
          criarPillBotao('+ Par', 50, 'add', (blk: Blockly.Block) => {
            aplicarMutacao(blk, () => {
              const b = blk as CountBlock;
              b.itemCount_ = (b.itemCount_ ?? 2) + 1;
            });
          })
        );
        if (count > 1) {
          head.appendField(
            criarPillBotao('− Par', 50, 'remove', (blk: Blockly.Block) => {
              aplicarMutacao(blk, () => {
                const b = blk as CountBlock;
                b.itemCount_ = Math.max(1, (b.itemCount_ ?? 2) - 1);
              });
            })
          );
        }
        this.appendEndRowInput('HEAD_END');

        for (let i = 0; i < count; i++) {
          this.appendValueInput(`NOTA_${i}`).setCheck('Number').appendField(`Nota ${i + 1}`);
          this.appendValueInput(`PESO_${i}`).setCheck('Number').appendField('peso');
          if (i < count - 1) {
            this.appendEndRowInput(`ROW_END_${i}`);
          }
        }

        for (let i = 0; i < count; i++) {
          const nc = this.getInput(`NOTA_${i}`)?.connection;
          if (nc && notas[i]) nc.connect(notas[i]!);
          const pc = this.getInput(`PESO_${i}`)?.connection;
          if (pc && pesos[i]) pc.connect(pesos[i]!);
        }
      });
    }
  };

  // Bloco variádico: MEDIA_MAIORES(qtd, n1, n2, ...)
  Blockly.Blocks['ge_fn_media_maiores'] = {
    init(this: CountBlock) {
      this.itemCount_ = 3;
      this.setOutput(true, 'Number');
      this.setInputsInline(true);
      this.setColour('#673b7d');
      this.setTooltip('MEDIA_MAIORES(qtd, nota1, nota2, ...): média das N maiores notas');
      this.updateShape_!();
    },
    saveExtraState(this: CountBlock) {
      return { count: this.itemCount_ ?? 3 };
    },
    loadExtraState(this: CountBlock, state: { count?: number }) {
      this.itemCount_ = Math.max(1, Number(state?.count ?? 3));
      this.updateShape_!();
    },
    updateShape_(this: CountBlock) {
      const count = Math.max(1, this.itemCount_ ?? 3);

      for (let i = count; ; i++) {
        const inp = this.getInput(`ARG${i}`);
        if (!inp) break;
        if (inp.connection?.targetConnection) inp.connection.disconnect();
      }

      const qtdConn = this.getInput('QTD')?.connection?.targetConnection ?? null;
      const conns: (Blockly.Connection | null)[] = [];
      for (let i = 0; i < count; i++) {
        conns[i] = this.getInput(`ARG${i}`)?.connection?.targetConnection ?? null;
      }

      semEventos(() => {
        while (this.inputList.length > 0) {
          this.removeInput(this.inputList[0].name, true);
        }

        this.appendValueInput('QTD').setCheck('Number').appendField('Média das');
        for (let i = 0; i < count; i++) {
          this.appendValueInput(`ARG${i}`)
            .setCheck('Number')
            .appendField(i === 0 ? 'maiores de' : ',');
        }

        const ctrl = this.appendDummyInput('CTRL');
        ctrl.appendField(
          criarPillBotao('+ Nota', 58, 'add', (blk: Blockly.Block) => {
            aplicarMutacao(blk, () => {
              const b = blk as CountBlock;
              b.itemCount_ = (b.itemCount_ ?? 3) + 1;
            });
          })
        );
        if (count > 1) {
          ctrl.appendField(
            criarPillBotao('−', 26, 'remove', (blk: Blockly.Block) => {
              aplicarMutacao(blk, () => {
                const b = blk as CountBlock;
                b.itemCount_ = Math.max(1, (b.itemCount_ ?? 3) - 1);
              });
            })
          );
        }

        const qc = this.getInput('QTD')?.connection;
        if (qc && qtdConn) qc.connect(qtdConn);
        for (let i = 0; i < count; i++) {
          const ac = this.getInput(`ARG${i}`)?.connection;
          if (ac && conns[i]) ac.connect(conns[i]!);
        }
      });
    }
  };
}

function shadowNum(valor: number): Record<string, unknown> {
  return { shadow: { type: 'ge_numero', fields: { VALUE: valor } } };
}

function shadowVar(nome: string): Record<string, unknown> {
  return { shadow: { type: 'ge_variavel', fields: { NAME: nome } } };
}

export function configurarBlocoStatus(block: Blockly.Block, allowedOutputs: string[] = []): void {
  if (block.type !== 'ge_status') return;
  const body = block.getInput('BODY');
  if (!body) return;

  const valorAtual = String(block.getFieldValue('VALUE') ?? '');
  const catalogo = (allowedOutputs || []).filter(Boolean);
  const usarDropdown = catalogo.length > 0 && (valorAtual === '' || catalogo.includes(valorAtual));

  const fieldAtual = block.getField('VALUE');
  const ehDropdownAtual = fieldAtual instanceof Blockly.FieldDropdown;

  if (usarDropdown) {
    const opcoes: [string, string][] = catalogo.map(item => [item, item]);
    const alvo = catalogo.includes(valorAtual) ? valorAtual : catalogo[0];
    semEventos(() => {
      body.removeField('VALUE', true);
      body.appendField(new Blockly.FieldDropdown(opcoes), 'VALUE');
      block.setFieldValue(alvo, 'VALUE');
    });
  } else if (ehDropdownAtual || !fieldAtual) {
    const alvo = valorAtual || 'APROVADO';
    semEventos(() => {
      if (fieldAtual) body.removeField('VALUE', true);
      body.appendField(new Blockly.FieldTextInput(alvo), 'VALUE');
    });
  }
}

export function detectarTipoSaidaDoWorkspace(workspace: Blockly.Workspace): 'NUMERIC' | 'CATEGORICAL' {
  const tops = workspace.getTopBlocks(true);
  const temCatComFilhos = tops.some(b => b.type === 'ge_formula_root_categorica' && b.getNextBlock() !== null);
  if (temCatComFilhos) return 'CATEGORICAL';
  const temNumComFilhos = tops.some(b => b.type === 'ge_formula_root' && b.getNextBlock() !== null);
  if (temNumComFilhos) return 'NUMERIC';
  if (tops.some(b => b.type === 'ge_formula_root_categorica')) return 'CATEGORICAL';
  return 'NUMERIC';
}

export function atualizarChecksRetornarPorRaiz(
  workspace: Blockly.Workspace,
  preservarConectados = false
): void {
  const fallbackTipo = obterConfigWorkspace(workspace).outputType;
  semEventos(() => {
    for (const blk of workspace.getBlocksByType('ge_retornar', false)) {
      const raiz = blk.getRootBlock();
      const tipo: 'NUMERIC' | 'CATEGORICAL' =
        raiz.type === 'ge_formula_root_categorica'
          ? 'CATEGORICAL'
          : raiz.type === 'ge_formula_root'
            ? 'NUMERIC'
            : fallbackTipo;
      const target = blk.getInputTargetBlock('VALUE');
      if (preservarConectados && tipo === 'NUMERIC' && target?.type === 'ge_status') {
        continue;
      }
      if (preservarConectados && tipo === 'CATEGORICAL' && target && target.type !== 'ge_status') {
        continue;
      }
      (blk as Blockly.Block & { outputType_?: 'NUMERIC' | 'CATEGORICAL' }).outputType_ = tipo;
      blk.getInput('VALUE')?.setCheck(tipo === 'CATEGORICAL' ? 'String' : 'Number');
    }
  });
}

export function configurarTipoSaidaWorkspace(
  workspace: Blockly.Workspace,
  outputType: 'NUMERIC' | 'CATEGORICAL',
  allowedOutputs: string[] = [],
  preservarConectados = false
): void {
  definirConfigWorkspace(workspace, outputType, allowedOutputs);
  atualizarChecksRetornarPorRaiz(workspace, preservarConectados);
  semEventos(() => {
    for (const blk of workspace.getBlocksByType('ge_status', false)) {
      configurarBlocoStatus(blk, allowedOutputs);
    }
  });
}

function shadowStatus(valor: string): Record<string, unknown> {
  return { shadow: { type: 'ge_status', fields: { VALUE: valor } } };
}

export function criarToolboxConfig(
  outputType: 'NUMERIC' | 'CATEGORICAL' = 'NUMERIC',
  allowedOutputs: string[] = []
): Blockly.utils.toolbox.ToolboxDefinition {
  const statusInicial = allowedOutputs.length > 0 ? allowedOutputs[0] : 'APROVADO';
  const categoriaStatus: Blockly.utils.toolbox.ToolboxItemInfo[] =
    outputType === 'CATEGORICAL'
      ? [
          {
            kind: 'category',
            name: 'Status',
            colour: '#7c3aed',
            contents: [{ kind: 'block', type: 'ge_status', fields: { VALUE: statusInicial } }]
          }
        ]
      : [];

  return {
    kind: 'categoryToolbox',
    contents: [
      {
        kind: 'category',
        name: 'Início',
        colour: '#8f6720',
        contents: [
          { kind: 'block', type: 'ge_formula_root' },
          { kind: 'block', type: 'ge_formula_root_categorica' }
        ]
      },
      ...categoriaStatus,
      {
        kind: 'category',
        name: 'Entradas',
        colour: '#9a5024',
        custom: 'GE_VARS'
      },
      {
        kind: 'category',
        name: 'Funções',
        colour: '#673b7d',
        contents: [
          {
            kind: 'block',
            type: 'ge_fn_variadic',
            extraState: { count: 2 },
            fields: { FN: 'MEDIA' },
            inputs: { ARG0: shadowVar('N1'), ARG1: shadowVar('N2') }
          },
          {
            kind: 'block',
            type: 'ge_fn_media_ponderada',
            extraState: { count: 2 },
            inputs: {
              NOTA_0: shadowVar('P1'),
              PESO_0: shadowNum(2),
              NOTA_1: shadowVar('P2'),
              PESO_1: shadowNum(3)
            }
          },
          {
            kind: 'block',
            type: 'ge_fn_se_vazio',
            inputs: { VAL: shadowVar('REC'), FALLBACK: shadowNum(0) }
          },
          {
            kind: 'block',
            type: 'ge_fn_limitar',
            inputs: { VAL: shadowVar('N1'), MIN: shadowNum(0), MAX: shadowNum(10) }
          },
          {
            kind: 'block',
            type: 'ge_fn_variadic',
            extraState: { count: 2 },
            fields: { FN: 'MAIOR' },
            inputs: { ARG0: shadowVar('P1'), ARG1: shadowVar('P2') }
          },
          {
            kind: 'block',
            type: 'ge_fn_variadic',
            extraState: { count: 2 },
            fields: { FN: 'MENOR' },
            inputs: { ARG0: shadowVar('P1'), ARG1: shadowVar('P2') }
          },
          {
            kind: 'block',
            type: 'ge_fn_variadic',
            extraState: { count: 2 },
            fields: { FN: 'SOMA' },
            inputs: { ARG0: shadowVar('P1'), ARG1: shadowVar('P2') }
          },
          {
            kind: 'block',
            type: 'ge_fn_media_maiores',
            extraState: { count: 3 },
            inputs: {
              QTD: shadowNum(2),
              ARG0: shadowVar('P1'),
              ARG1: shadowVar('P2'),
              ARG2: shadowVar('P3')
            }
          },
          {
            kind: 'block',
            type: 'ge_fn_arred',
            inputs: { VAL: shadowVar('N1'), CASAS: shadowNum(1) }
          }
        ]
      },
      {
        kind: 'category',
        name: 'Matemática',
        colour: '#1e6650',
        contents: [
          { kind: 'block', type: 'ge_numero', fields: { VALUE: 6 } },
          { kind: 'block', type: 'ge_porcentagem', fields: { VALUE: 30 } },
          {
            kind: 'block',
            type: 'ge_aritmetica',
            fields: { OP: '+' },
            inputs: { A: shadowVar('N1'), B: shadowVar('N2') }
          },
          {
            kind: 'block',
            type: 'ge_aritmetica',
            fields: { OP: '*' },
            inputs: { A: shadowVar('P1'), B: { shadow: { type: 'ge_porcentagem', fields: { VALUE: 50 } } } }
          }
        ]
      },
      {
        kind: 'category',
        name: 'Condições',
        colour: '#1e5f74',
        contents: [
          {
            kind: 'block',
            type: 'ge_comparacao',
            fields: { OP: '>=' },
            inputs: { A: shadowVar('N1'), B: shadowNum(6) }
          },
          { kind: 'block', type: 'ge_logico_bin', fields: { OP: 'E' } },
          { kind: 'block', type: 'ge_logico_bin', fields: { OP: 'OU' } },
          { kind: 'block', type: 'ge_logico_nao' }
        ]
      },
      {
        kind: 'category',
        name: 'Fluxo',
        colour: '#4a3f8c',
        contents: [
          {
            kind: 'block',
            type: 'ge_definir',
            fields: { NAME: 'media_parcial' },
            inputs: { VALUE: shadowNum(0) }
          },
          {
            kind: 'block',
            type: 'ge_se_senao',
            extraState: { elseIfCount: 0 },
            inputs: {
              COND0: {
                block: {
                  type: 'ge_comparacao',
                  fields: { OP: '>=' },
                  inputs: { A: shadowVar('N1'), B: shadowNum(6) }
                }
              },
              DO0: {
                block: {
                  type: 'ge_retornar',
                  ...(outputType === 'CATEGORICAL' ? { extraState: { outputType: 'CATEGORICAL' } } : {}),
                  inputs: { VALUE: outputType === 'CATEGORICAL' ? shadowStatus(statusInicial) : shadowVar('N1') }
                }
              },
              ELSE: {
                block: {
                  type: 'ge_retornar',
                  ...(outputType === 'CATEGORICAL' ? { extraState: { outputType: 'CATEGORICAL' } } : {}),
                  inputs: { VALUE: outputType === 'CATEGORICAL' ? shadowStatus(allowedOutputs[1] || 'REPROVADO') : shadowNum(0) }
                }
              }
            }
          },
          {
            kind: 'block',
            type: 'ge_se_senao',
            extraState: { elseIfCount: 1 },
            inputs: {
              COND0: {
                block: {
                  type: 'ge_comparacao',
                  fields: { OP: '>=' },
                  inputs: { A: shadowVar('N1'), B: shadowNum(7) }
                }
              },
              DO0: {
                block: {
                  type: 'ge_retornar',
                  ...(outputType === 'CATEGORICAL' ? { extraState: { outputType: 'CATEGORICAL' } } : {}),
                  inputs: { VALUE: outputType === 'CATEGORICAL' ? shadowStatus(statusInicial) : shadowVar('N1') }
                }
              },
              COND1: {
                block: {
                  type: 'ge_comparacao',
                  fields: { OP: '>=' },
                  inputs: { A: shadowVar('N1'), B: shadowNum(4) }
                }
              },
              DO1: {
                block: {
                  type: 'ge_retornar',
                  ...(outputType === 'CATEGORICAL' ? { extraState: { outputType: 'CATEGORICAL' } } : {}),
                  inputs: { VALUE: outputType === 'CATEGORICAL' ? shadowStatus(allowedOutputs[1] || 'EXAME') : shadowVar('N1') }
                }
              },
              ELSE: {
                block: {
                  type: 'ge_retornar',
                  ...(outputType === 'CATEGORICAL' ? { extraState: { outputType: 'CATEGORICAL' } } : {}),
                  inputs: { VALUE: outputType === 'CATEGORICAL' ? shadowStatus(allowedOutputs[2] || 'REPROVADO') : shadowNum(0) }
                }
              }
            }
          },
          {
            kind: 'block',
            type: 'ge_caso_quando',
            extraState: { quandoCount: 2 },
            inputs: {
              COND0: {
                block: {
                  type: 'ge_comparacao',
                  fields: { OP: '>=' },
                  inputs: { A: shadowVar('N1'), B: shadowNum(9) }
                }
              },
              DO0: {
                block: {
                  type: 'ge_retornar',
                  ...(outputType === 'CATEGORICAL' ? { extraState: { outputType: 'CATEGORICAL' } } : {}),
                  inputs: { VALUE: outputType === 'CATEGORICAL' ? shadowStatus(statusInicial) : shadowNum(10) }
                }
              },
              COND1: {
                block: {
                  type: 'ge_comparacao',
                  fields: { OP: '>=' },
                  inputs: { A: shadowVar('N1'), B: shadowNum(7) }
                }
              },
              DO1: {
                block: {
                  type: 'ge_retornar',
                  ...(outputType === 'CATEGORICAL' ? { extraState: { outputType: 'CATEGORICAL' } } : {}),
                  inputs: { VALUE: outputType === 'CATEGORICAL' ? shadowStatus(allowedOutputs[1] || 'EXAME') : shadowVar('N1') }
                }
              },
              ELSE: {
                block: {
                  type: 'ge_retornar',
                  ...(outputType === 'CATEGORICAL' ? { extraState: { outputType: 'CATEGORICAL' } } : {}),
                  inputs: { VALUE: outputType === 'CATEGORICAL' ? shadowStatus(allowedOutputs[2] || 'REPROVADO') : shadowNum(0) }
                }
              }
            }
          },
          {
            kind: 'block',
            type: 'ge_retornar',
            ...(outputType === 'CATEGORICAL' ? { extraState: { outputType: 'CATEGORICAL' } } : {}),
            inputs: { VALUE: outputType === 'CATEGORICAL' ? shadowStatus(statusInicial) : shadowNum(0) }
          }
        ]
      }
    ]
  };
}
