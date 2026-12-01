package com.gradeengine.formula.application;

import java.util.List;
import java.util.Set;

public record ResultadoValidacaoContrato(
    boolean valido,
    Set<String> variaveisDetectadas,
    List<String> erros,
    List<String> avisos
) {
    public static ResultadoValidacaoContrato valido(Set<String> variaveis, List<String> avisos) {
        return new ResultadoValidacaoContrato(true, variaveis, List.of(), avisos != null ? avisos : List.of());
    }

    public static ResultadoValidacaoContrato invalido(List<String> erros) {
        return new ResultadoValidacaoContrato(false, Set.of(), erros != null ? erros : List.of(), List.of());
    }
}
