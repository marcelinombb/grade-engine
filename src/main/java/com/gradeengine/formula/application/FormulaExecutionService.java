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
        BigDecimal resultado;
        try {
            resultado = engine.avaliarDecimal(
                versao.expression(),
                contexto,
                versao.roundingPolicy()
            );
        } catch (ErroDoMotor erro) {
            throw new IllegalArgumentException("Erro ao calcular notas do aluno: " + erro.getMessage(), erro);
        }

        FormulaExecution execucao = FormulaExecution.registrar(
            formulaCode,
            versao.version(),
            contextReference,
            inputs,
            resultado
        );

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
                BigDecimal resultado = engine.avaliarDecimal(
                    versao.expression(),
                    contexto,
                    versao.roundingPolicy()
                );

                FormulaExecution execucao = executionRepository.salvar(
                    FormulaExecution.registrar(
                        formulaCode,
                        versao.version(),
                        item.contextReference(),
                        item.inputs(),
                        resultado
                    )
                );

                sucessos++;
                saidas.add(new ResultadoLoteExecucao.ItemSaidaLote(
                    item.contextReference(), true, resultado, execucao.id(), null
                ));
            } catch (Exception erro) {
                falhas++;
                saidas.add(new ResultadoLoteExecucao.ItemSaidaLote(
                    item.contextReference(), false, null, null, erro.getMessage()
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
            return engine.avaliarDecimal(expressao, contexto, politica);
        } catch (ErroDoMotor erro) {
            throw new IllegalArgumentException("Erro na simulação: " + erro.getMessage(), erro);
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
