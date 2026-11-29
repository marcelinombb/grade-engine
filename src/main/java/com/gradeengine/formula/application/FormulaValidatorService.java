package com.gradeengine.formula.application;

import com.gradeengine.api.*;
import com.gradeengine.engine.ast.*;
import com.gradeengine.engine.functions.*;
import com.gradeengine.engine.interpreter.*;
import com.gradeengine.engine.io.*;
import com.gradeengine.engine.lexer.*;
import com.gradeengine.engine.parser.*;
import com.gradeengine.engine.validator.*;
import com.gradeengine.formula.config.*;
import com.gradeengine.formula.domain.*;
import com.gradeengine.formula.infrastructure.persistence.*;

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
        return validar(versao.expression(), versao.inputsSchema());
    }

    public ResultadoValidacaoContrato validar(String expressao, Map<String, DefinicaoInput> schema) {
        ResultadoValidacao resultadoValidacao = engine.validarFormula(expressao);
        if (!resultadoValidacao.valida()) {
            ResultadoValidacao.Invalida invalida = (ResultadoValidacao.Invalida) resultadoValidacao;
            return ResultadoValidacaoContrato.invalido(List.of(invalida.mensagemDeErro()));
        }

        ResultadoValidacao.Valida valida = (ResultadoValidacao.Valida) resultadoValidacao;
        Set<String> variaveisDetectadas = valida.variaveis();

        List<String> erros = new ArrayList<>();
        List<String> avisos = new ArrayList<>();

        // 1. Checa se todas as variáveis da expressão existem no schema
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

        // 2. Avisos de variáveis declaradas que não são utilizadas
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
