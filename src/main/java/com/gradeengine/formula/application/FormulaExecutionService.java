package com.gradeengine.formula.application;

import com.gradeengine.engine.interpreter.ContextoDeCalculo;
import com.gradeengine.engine.interpreter.ErroDoMotor;
import com.gradeengine.engine.interpreter.GradeEngine;
import com.gradeengine.engine.interpreter.PoliticaArredondamento;
import com.gradeengine.engine.interpreter.ResultadoAvaliacao;
import com.gradeengine.engine.interpreter.ResultadoMeta;
import com.gradeengine.engine.interpreter.ResultadoSimulacao;
import com.gradeengine.engine.interpreter.ValorFormula;
import com.gradeengine.formula.domain.DefinicaoInput;
import com.gradeengine.formula.domain.FormulaExecution;
import com.gradeengine.formula.domain.FormulaVersion;
import com.gradeengine.formula.domain.StatusVersao;
import com.gradeengine.formula.domain.TipoSaida;
import com.gradeengine.formula.infrastructure.persistence.FormulaExecutionRepository;
import com.gradeengine.formula.infrastructure.persistence.FormulaVersionRepository;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class FormulaExecutionService {

    private final FormulaExecutionRepository executionRepository;
    private final FormulaVersionRepository versionRepository;
    private final GradeEngine engine;

    public FormulaExecutionService(
        FormulaExecutionRepository executionRepository,
        FormulaVersionRepository versionRepository,
        GradeEngine engine
    ) {
        this.executionRepository = Objects.requireNonNull(executionRepository);
        this.versionRepository = Objects.requireNonNull(versionRepository);
        this.engine = engine != null ? engine : new GradeEngine();
    }

    public FormulaExecution executar(
        String formulaCode,
        String versaoEspecifica,
        String contextReference,
        Map<String, BigDecimal> inputs
    ) {
        FormulaVersion versao = obterVersaoParaExecucao(formulaCode, versaoEspecifica);

        ContextoDeCalculo contexto = ContextoDeCalculo.deDecimais(inputs);
        ValorFormula valor;
        try {
            valor = engine.avaliarValor(
                versao.expression(),
                contexto,
                versao.roundingPolicy()
            );
        } catch (ErroDoMotor erro) {
            throw new IllegalArgumentException("Erro ao calcular notas do aluno: " + erro.getMessage(), erro);
        }

        FormulaExecution execucao = valor.isTexto()
            ? FormulaExecution.registrarCategorico(formulaCode, versao.version(), contextReference, inputs, valor.comoTexto())
            : FormulaExecution.registrar(formulaCode, versao.version(), contextReference, inputs, valor.comoDecimal());

        return executionRepository.salvar(execucao);
    }

    public ResultadoLoteExecucao executarLote(
        String formulaCode,
        String versaoEspecifica,
        List<ResultadoLoteExecucao.ItemEntradaLote> itens
    ) {
        FormulaVersion versao = obterVersaoParaExecucao(formulaCode, versaoEspecifica);

        List<ResultadoLoteExecucao.ItemSaidaLote> saidas = new ArrayList<>();
        int sucessos = 0;
        int falhas = 0;

        for (ResultadoLoteExecucao.ItemEntradaLote item : itens) {
            ContextoDeCalculo contexto = ContextoDeCalculo.deDecimais(item.inputs());
            try {
                ValorFormula valor = engine.avaliarValor(
                    versao.expression(),
                    contexto,
                    versao.roundingPolicy()
                );

                FormulaExecution execucao = executionRepository.salvar(
                    valor.isTexto()
                        ? FormulaExecution.registrarCategorico(
                            formulaCode, versao.version(), item.contextReference(), item.inputs(), valor.comoTexto()
                        )
                        : FormulaExecution.registrar(
                            formulaCode, versao.version(), item.contextReference(), item.inputs(), valor.comoDecimal()
                        )
                );

                sucessos++;
                saidas.add(new ResultadoLoteExecucao.ItemSaidaLote(
                    item.contextReference(),
                    true,
                    valor.isDecimal() ? valor.comoDecimal() : null,
                    valor.isTexto() ? TipoSaida.CATEGORICAL : TipoSaida.NUMERIC,
                    valor.isTexto() ? valor.comoTexto() : null,
                    execucao.id(),
                    null
                ));
            } catch (Exception erro) {
                falhas++;
                saidas.add(new ResultadoLoteExecucao.ItemSaidaLote(
                    item.contextReference(), false, null, null, null, null, erro.getMessage()
                ));
            }
        }

        return new ResultadoLoteExecucao(formulaCode, versao.version(), itens.size(), sucessos, falhas, saidas);
    }

    public BigDecimal simular(
        String formulaCode,
        String versaoEspecifica,
        Map<String, BigDecimal> inputs
    ) {
        return simular(formulaCode, versaoEspecifica, null, inputs, null);
    }

    public BigDecimal simular(
        String formulaCode,
        String versaoEspecifica,
        String expressaoOpcional,
        Map<String, BigDecimal> inputs,
        PoliticaArredondamento politicaOpcional
    ) {
        return simularComTrilha(formulaCode, versaoEspecifica, expressaoOpcional, inputs, politicaOpcional).resultado();
    }

    public ResultadoSimulacao simularComTrilha(
        String formulaCode,
        String versaoEspecifica,
        String expressaoOpcional,
        Map<String, BigDecimal> inputs,
        PoliticaArredondamento politicaOpcional
    ) {
        FormulaVersion versao = versionRepository.buscarPorFormulaEVersao(formulaCode, versaoEspecifica)
            .orElseThrow(() -> new IllegalArgumentException("Versão " + versaoEspecifica + " não encontrada para " + formulaCode));

        String expressao = (expressaoOpcional != null && !expressaoOpcional.isBlank())
            ? expressaoOpcional
            : versao.expression();

        PoliticaArredondamento politica = politicaOpcional != null
            ? politicaOpcional
            : versao.roundingPolicy();

        ContextoDeCalculo contexto = ContextoDeCalculo.deDecimais(inputs);
        try {
            return engine.avaliarDecimalComTrilha(expressao, contexto, politica);
        } catch (ErroDoMotor erro) {
            throw new IllegalArgumentException("Erro na simulação: " + erro.getMessage(), erro);
        }
    }

    public ResultadoAvaliacao simularValorComTrilha(
        String formulaCode,
        String versaoEspecifica,
        String expressaoOpcional,
        Map<String, BigDecimal> inputs,
        PoliticaArredondamento politicaOpcional
    ) {
        FormulaVersion versao = versionRepository.buscarPorFormulaEVersao(formulaCode, versaoEspecifica)
            .orElseThrow(() -> new IllegalArgumentException("Versão " + versaoEspecifica + " não encontrada para " + formulaCode));

        String expressao = (expressaoOpcional != null && !expressaoOpcional.isBlank())
            ? expressaoOpcional
            : versao.expression();

        PoliticaArredondamento politica = politicaOpcional != null
            ? politicaOpcional
            : versao.roundingPolicy();

        ContextoDeCalculo contexto = ContextoDeCalculo.deDecimais(inputs);
        try {
            return engine.avaliarValorComTrilha(expressao, contexto, politica);
        } catch (ErroDoMotor erro) {
            throw new IllegalArgumentException("Erro na simulação: " + erro.getMessage(), erro);
        }
    }

    public ResultadoMeta calcularNotaNecessaria(
        String formulaCode,
        String versaoEspecifica,
        String expressaoOpcional,
        Map<String, BigDecimal> inputsAtuais,
        String variavelAlvo,
        BigDecimal meta,
        BigDecimal minOpcional,
        BigDecimal maxOpcional,
        PoliticaArredondamento politicaOpcional
    ) {
        if (variavelAlvo == null || variavelAlvo.isBlank()) {
            throw new IllegalArgumentException("Variável alvo não informada");
        }
        if (meta == null) {
            throw new IllegalArgumentException("Meta de nota não informada");
        }

        FormulaVersion versao = versionRepository.buscarPorFormulaEVersao(formulaCode, versaoEspecifica)
            .orElseThrow(() -> new IllegalArgumentException("Versão " + versaoEspecifica + " não encontrada para " + formulaCode));

        String expressao = (expressaoOpcional != null && !expressaoOpcional.isBlank())
            ? expressaoOpcional
            : versao.expression();

        PoliticaArredondamento politica = politicaOpcional != null
            ? politicaOpcional
            : versao.roundingPolicy();

        DefinicaoInput def = versao.inputsSchema().get(variavelAlvo);
        BigDecimal min = minOpcional != null ? minOpcional : (def != null && def.min() != null ? def.min() : BigDecimal.ZERO);
        BigDecimal max = maxOpcional != null ? maxOpcional : (def != null && def.max() != null ? def.max() : BigDecimal.TEN);
        if (min.compareTo(max) > 0) {
            throw new IllegalArgumentException("Intervalo inválido: min maior que max");
        }

        BigDecimal passo = new BigDecimal("0.1");
        Map<String, BigDecimal> mapa = new java.util.HashMap<>(inputsAtuais != null ? inputsAtuais : Map.of());

        try {
            mapa.put(variavelAlvo, min);
            BigDecimal notaMin = engine.avaliarDecimal(expressao, ContextoDeCalculo.deDecimais(mapa), politica);

            mapa.put(variavelAlvo, max);
            BigDecimal notaMax = engine.avaliarDecimal(expressao, ContextoDeCalculo.deDecimais(mapa), politica);

            if (notaMin.compareTo(meta) >= 0) {
                return new ResultadoMeta(
                    true, true, min, notaMin, notaMax,
                    "Meta " + meta.stripTrailingZeros().toPlainString() + " já atingida mesmo com " + min.stripTrailingZeros().toPlainString() + " em " + variavelAlvo + " (nota final: " + notaMin.toPlainString() + ")."
                );
            }

            BigDecimal atual = min;
            while (atual.compareTo(max) <= 0) {
                mapa.put(variavelAlvo, atual);
                BigDecimal res = engine.avaliarDecimal(expressao, ContextoDeCalculo.deDecimais(mapa), politica);
                if (res.compareTo(meta) >= 0) {
                    return new ResultadoMeta(
                        true, false, atual, notaMin, notaMax,
                        "Precisa tirar pelo menos " + atual.stripTrailingZeros().toPlainString() + " em " + variavelAlvo + " para atingir " + meta.stripTrailingZeros().toPlainString() + "."
                    );
                }
                atual = atual.add(passo);
            }

            return new ResultadoMeta(
                false, false, null, notaMin, notaMax,
                "Meta " + meta.stripTrailingZeros().toPlainString() + " inalcançável: mesmo tirando " + max.stripTrailingZeros().toPlainString() + " em " + variavelAlvo + ", a nota final seria " + notaMax.toPlainString() + "."
            );
        } catch (ErroDoMotor erro) {
            throw new IllegalArgumentException("Erro ao calcular nota necessária: " + erro.getMessage(), erro);
        }
    }

    private FormulaVersion obterVersaoParaExecucao(String formulaCode, String versaoEspecifica) {
        if (versaoEspecifica != null && !versaoEspecifica.isBlank()) {
            FormulaVersion versao = versionRepository.buscarPorFormulaEVersao(formulaCode, versaoEspecifica)
                .orElseThrow(() -> new IllegalArgumentException("Versão " + versaoEspecifica + " não encontrada para " + formulaCode));
            if (versao.status() != StatusVersao.PUBLISHED && versao.status() != StatusVersao.DEPRECATED) {
                throw new IllegalStateException("Apenas versões PUBLICADAS ou DEPRECIADAS podem ser executadas oficialmente em produção.");
            }
            return versao;
        }

        return versionRepository.buscarUltimaPublicada(formulaCode)
            .orElseThrow(() -> new IllegalStateException("Nenhuma versão PUBLICADA encontrada para a fórmula " + formulaCode));
    }
}
