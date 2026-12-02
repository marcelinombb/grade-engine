import { Injectable } from '@angular/core';
import {
  DefinicaoInput,
  Formula,
  FormulaTestCase,
  FormulaVersion,
  RelatorioTestes,
  RoundingPolicy
} from './formula.service';

export interface ShadowRunRow {
  aluno: string;
  inputs: Record<string, number>;
  notaBase: number | null;
  notaCandidata: number | null;
  delta: number | null;
  mudouSituacao: boolean;
  situacaoBase: string;
  situacaoCandidata: string;
}

export interface ShadowRunSummary {
  total: number;
  subiram: number;
  cairam: number;
  mantiveram: number;
  mudaramSituacao: number;
  rows: ShadowRunRow[];
}

export type AvaliadorClientFn = (
  formula: string,
  inputs: Record<string, number>,
  roundingPolicy?: { precision?: number; mode?: string }
) => { ok: boolean; resultado?: number; erro?: string };

@Injectable({
  providedIn: 'root'
})
export class GovernanceService {

  gerarEspecificacaoFormal(v: FormulaVersion | null): string {
    if (!v) return 'Nenhuma versão selecionada.';

    const inputsLines = Object.entries(v.inputsSchema || {}).map(([k, d]) => {
      const nome = d.nome || d.name || k;
      const tipo = d.tipo || d.type || 'DECIMAL';
      const min = d.min !== undefined ? d.min : 0;
      const max = d.max !== undefined ? d.max : 10;
      const req = d.obrigatorio !== undefined ? d.obrigatorio : (d.required !== undefined ? d.required : true);
      const desc = d.descricao || d.description || '';
      return `    ${nome}: ${tipo} [min=${min}, max=${max}, required=${req}] // ${desc}`;
    }).join('\n');

    return `
// AUDITORIA E ESPECIFICAÇÃO FORMAL DA VERSÃO ${v.version}
Fórmula: ${v.formulaCode}
Status: ${v.status}
Criada em: ${v.createdAt || 'N/A'}
Publicada em: ${v.publishedAt || 'Não publicada'}
Publicada por: ${v.publishedBy || 'N/A'}

FORMULA ${v.formulaCode} {
  INPUTS {
${inputsLines}
  }

  POLICY {
    precision: ${v.roundingPolicy?.precision || 1}
    mode: ${v.roundingPolicy?.mode || 'HALF_UP'}
  }

  CALCULATE {
    resultado = ${v.expression}
  }

  OUTPUT resultado
}
    `.trim();
  }

  exportarAtaMarkdown(
    formula: Formula,
    version: FormulaVersion,
    specFormal: string,
    rounding: RoundingPolicy,
    testCases: FormulaTestCase[]
  ): void {
    const conteudo = `# Ata de Governança — ${formula.name} (${formula.code})\n\n` +
      `- **Versão:** v${version.version}\n` +
      `- **Status:** ${version.status}\n` +
      `- **Categoria:** ${formula.category}\n` +
      `- **Criada em:** ${version.createdAt || 'N/A'}\n` +
      `- **Publicada em:** ${version.publishedAt || 'Não publicada'}\n` +
      `- **Publicada por:** ${version.publishedBy || 'N/A'}\n` +
      `- **Arredondamento:** ${rounding.precision} casa(s), modo \`${rounding.mode}\`\n\n` +
      `## Especificação Formal\n\n\`\`\`text\n${specFormal.trim()}\n\`\`\`\n\n` +
      `## Quality Gate (Casos de Teste: ${testCases.length})\n\n` +
      testCases.map(t => `- **${t.description}**: entradas \`${JSON.stringify(t.inputs)}\` → esperado **${t.expectedOutput}**`).join('\n') +
      `\n`;
    this.baixarArquivo(`${formula.code}_v${version.version}_ata.md`, conteudo, 'text/markdown;charset=utf-8');
  }

  exportarFichaJson(
    formula: Formula,
    version: FormulaVersion,
    expression: string,
    rounding: RoundingPolicy,
    testCases: FormulaTestCase[],
    testReport: RelatorioTestes | null
  ): void {
    const payload = {
      exportedAt: new Date().toISOString(),
      formula,
      version: { ...version, expression, roundingPolicy: rounding },
      testCases,
      lastQualityGateReport: testReport
    };
    this.baixarArquivo(`${formula.code}_v${version.version}_ficha.json`, JSON.stringify(payload, null, 2), 'application/json;charset=utf-8');
  }

  executarShadowRun(
    avaliador: AvaliadorClientFn,
    schema: Record<string, DefinicaoInput>,
    baseExpression: string,
    basePolicy: RoundingPolicy,
    candExpression: string,
    candPolicy: RoundingPolicy,
    passingGrade: number
  ): ShadowRunSummary {
    const keys = Object.keys(schema || {});
    const perfis = [
      { aluno: 'Ana Silva (Alto desempenho)', fator: 0.92, rec: 0.9 },
      { aluno: 'Bruno Costa (Bom)', fator: 0.78, rec: 0.8 },
      { aluno: 'Carla Souza (No limite)', fator: 0.60, rec: 0.65 },
      { aluno: 'Diego Lima (Quase lá)', fator: 0.56, rec: 0.72 },
      { aluno: 'Eduarda Melo (Recuperação forte)', fator: 0.42, rec: 0.85 },
      { aluno: 'Felipe Rocha (Recuperação média)', fator: 0.45, rec: 0.65 },
      { aluno: 'Gabriela Dias (Recuperação fraca)', fator: 0.35, rec: 0.45 },
      { aluno: 'Henrique Alves (Baixo)', fator: 0.25, rec: 0.30 },
      { aluno: 'Isabela Nunes (Assimetria)', fator: 0.85, rec: 0.40 },
      { aluno: 'João Pedro (Nota máxima)', fator: 1.0, rec: 1.0 }
    ];

    const rows: ShadowRunRow[] = perfis.map((p, idx) => {
      const inputs: Record<string, number> = {};
      keys.forEach((k, kIdx) => {
        const inp = schema[k];
        const min = inp?.min !== undefined ? inp.min : 0;
        const max = inp?.max !== undefined ? inp.max : 10;
        const isRec = k.toUpperCase().includes('REC') || k.toUpperCase().includes('SUB') || k.toUpperCase().includes('EXAME');
        const variacao = ((idx + kIdx) % 3 === 0 ? -0.05 : ((idx + kIdx) % 3 === 1 ? 0.05 : 0));
        const f = Math.max(0, Math.min(1, (isRec ? p.rec : p.fator) + variacao));
        inputs[k] = Number((min + (max - min) * f).toFixed(1));
      });

      const rBase = avaliador(baseExpression, inputs, basePolicy);
      const rCand = avaliador(candExpression, inputs, candPolicy);
      const notaBase = rBase.ok && rBase.resultado !== undefined ? rBase.resultado : null;
      const notaCandidata = rCand.ok && rCand.resultado !== undefined ? rCand.resultado : null;
      const delta = notaBase !== null && notaCandidata !== null ? Number((notaCandidata - notaBase).toFixed(2)) : null;
      const sitBase = notaBase !== null ? (notaBase >= passingGrade ? 'Aprovado' : 'Reprovado') : 'Erro';
      const sitCand = notaCandidata !== null ? (notaCandidata >= passingGrade ? 'Aprovado' : 'Reprovado') : 'Erro';

      return {
        aluno: p.aluno,
        inputs,
        notaBase,
        notaCandidata,
        delta,
        mudouSituacao: sitBase !== sitCand,
        situacaoBase: sitBase,
        situacaoCandidata: sitCand
      };
    });

    return {
      total: rows.length,
      subiram: rows.filter(r => r.delta !== null && r.delta > 0).length,
      cairam: rows.filter(r => r.delta !== null && r.delta < 0).length,
      mantiveram: rows.filter(r => r.delta !== null && r.delta === 0).length,
      mudaramSituacao: rows.filter(r => r.mudouSituacao).length,
      rows
    };
  }

  private baixarArquivo(filename: string, content: string, mimeType: string): void {
    const blob = new Blob([content], { type: mimeType });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    a.click();
    URL.revokeObjectURL(url);
  }
}
