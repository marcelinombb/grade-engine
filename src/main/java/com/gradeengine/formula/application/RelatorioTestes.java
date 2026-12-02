package com.gradeengine.formula.application;

import java.math.BigDecimal;
import java.util.List;

public record RelatorioTestes(
    boolean todosPassaram,
    int total,
    int passou,
    int falhou,
    List<ItemResultadoTeste> itens
) {
    public record ItemResultadoTeste(
        String testId,
        String descricao,
        boolean passou,
        BigDecimal esperado,
        BigDecimal obtido,
        String esperadoTexto,
        String obtidoTexto,
        String mensagemErro
    ) {
        public ItemResultadoTeste(
            String testId,
            String descricao,
            boolean passou,
            BigDecimal esperado,
            BigDecimal obtido,
            String mensagemErro
        ) {
            this(testId, descricao, passou, esperado, obtido, null, null, mensagemErro);
        }
    }
}
