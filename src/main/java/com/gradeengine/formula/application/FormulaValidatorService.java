package com.gradeengine.formula.application;

import com.gradeengine.engine.ast.Expr;
import com.gradeengine.engine.interpreter.ErroDoMotor;
import com.gradeengine.engine.interpreter.GradeEngine;
import com.gradeengine.engine.validator.InferidorDeTipo;
import com.gradeengine.engine.validator.ResultadoValidacao;
import com.gradeengine.engine.validator.TipoValor;
import com.gradeengine.formula.domain.DefinicaoInput;
import com.gradeengine.formula.domain.FormulaVersion;
import com.gradeengine.formula.domain.TipoSaida;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class FormulaValidatorService {

    private final GradeEngine engine;

    public FormulaValidatorService(GradeEngine engine) {
        this.engine = engine != null ? engine : new GradeEngine();
    }

    public ResultadoValidacaoContrato validar(FormulaVersion versao) {
        return validar(versao.expression(), versao.inputsSchema(), versao.outputType(), versao.allowedOutputs());
    }

    public ResultadoValidacaoContrato validar(String expressao, Map<String, DefinicaoInput> schema) {
        return validar(expressao, schema, TipoSaida.NUMERIC, List.of());
    }

    public ResultadoValidacaoContrato validar(
        String expressao,
        Map<String, DefinicaoInput> schema,
        TipoSaida outputType,
        List<String> allowedOutputs
    ) {
        ResultadoValidacao resultadoValidacao = engine.validarFormula(expressao);
        if (!resultadoValidacao.valida()) {
            ResultadoValidacao.Invalida invalida = (ResultadoValidacao.Invalida) resultadoValidacao;
            return ResultadoValidacaoContrato.invalido(List.of(invalida.mensagemDeErro()));
        }

        ResultadoValidacao.Valida valida = (ResultadoValidacao.Valida) resultadoValidacao;
        Set<String> variaveisDetectadas = valida.variaveis();
        TipoSaida tipoContrato = outputType != null ? outputType : TipoSaida.NUMERIC;

        List<String> erros = new ArrayList<>();
        List<String> avisos = new ArrayList<>();

        // 1. Consistência entre contrato declarado e tipo inferido da AST
        if (tipoContrato == TipoSaida.CATEGORICAL && valida.tipoSaida() != TipoValor.TEXT) {
            erros.add("Contrato declarado como CATEGORICAL, mas a expressão retorna valor numérico.");
        } else if (tipoContrato == TipoSaida.NUMERIC && valida.tipoSaida() != TipoValor.NUMERIC) {
            erros.add("Contrato declarado como NUMERIC, mas a expressão retorna texto.");
        }

        // 2. Validação do catálogo de saídas permitidas (quando declarado)
        if (tipoContrato == TipoSaida.CATEGORICAL && allowedOutputs != null && !allowedOutputs.isEmpty()) {
            try {
                Expr ast = engine.parsear(expressao);
                Set<String> literais = InferidorDeTipo.coletarLiteraisTexto(ast);
                for (String literal : literais) {
                    if (!allowedOutputs.contains(literal)) {
                        erros.add("Literal textual '" + literal + "' não pertence às saídas permitidas: " + allowedOutputs);
                    }
                }
            } catch (ErroDoMotor erro) {
                erros.add(erro.getMessage());
            }
        }

        // 3. Checa se todas as variáveis da expressão existem no schema
        for (String varDetectada : variaveisDetectadas) {
            boolean declarada = schema != null && schema.keySet().stream()
                .anyMatch(k -> k.equalsIgnoreCase(varDetectada));
            if (!declarada) {
                erros.add("Variável '" + varDetectada + "' utilizada na expressão mas não declarada no schema de entradas.");
            }
        }

        if (!erros.isEmpty()) {
            return ResultadoValidacaoContrato.invalido(erros);
        }

        // 4. Avisos de variáveis declaradas que não são utilizadas
        if (schema != null) {
            for (Map.Entry<String, DefinicaoInput> entry : schema.entrySet()) {
                String nome = entry.getKey();
                boolean usada = variaveisDetectadas.stream().anyMatch(v -> v.equalsIgnoreCase(nome));
                if (!usada && entry.getValue().obrigatorio()) {
                    avisos.add("Variável '" + nome + "' declarada como obrigatória no schema mas não é utilizada na fórmula.");
                }
            }
        }

        return ResultadoValidacaoContrato.valido(variaveisDetectadas, avisos);
    }
}
