package com.gradeengine.api;

import com.gradeengine.engine.interpreter.PassoDeCalculo;
import com.gradeengine.engine.interpreter.PoliticaArredondamento;
import com.gradeengine.engine.interpreter.ResultadoAvaliacao;
import com.gradeengine.engine.interpreter.ValorFormula;
import com.gradeengine.formula.application.ResultadoLoteExecucao;
import com.gradeengine.formula.domain.DefinicaoInput;
import com.gradeengine.formula.domain.FormulaExecution;
import com.gradeengine.formula.domain.TipoSaida;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Contratos tipados de entrada e saída (DTOs) da API REST de Fórmulas Acadêmicas.
 */
public final class FormulaDtos {

    private FormulaDtos() {
    }

    public record CriarFormulaRequest(
        String code,
        String name,
        String description,
        String category
    ) {
        public String descricaoSegura() {
            return description != null ? description : "";
        }

        public String categoriaSegura() {
            return (category != null && !category.isBlank()) ? category : "GERAL";
        }
    }

    public record InputSchemaPayload(
        @JsonAlias({"type", "tipo"}) String type,
        BigDecimal min,
        BigDecimal max,
        @JsonAlias({"required", "obrigatorio"}) Boolean required,
        @JsonAlias({"description", "descricao"}) String description
    ) {
        public DefinicaoInput toDomain(String chave) {
            return new DefinicaoInput(
                chave,
                type != null ? type : "DECIMAL",
                min != null ? min : BigDecimal.ZERO,
                max != null ? max : BigDecimal.TEN,
                required != null ? required : true,
                description != null ? description : ""
            );
        }
    }

    public record RoundingPolicyPayload(
        Integer precision,
        String mode
    ) {
        public PoliticaArredondamento toDomain() {
            int casas = precision != null ? precision : 1;
            RoundingMode rm = (mode != null && !mode.isBlank())
                ? RoundingMode.valueOf(mode)
                : RoundingMode.HALF_UP;
            return new PoliticaArredondamento(casas, rm);
        }
    }

    public record SalvarVersaoRequest(
        String version,
        String expression,
        @JsonAlias({"inputs_schema", "inputsSchema"}) Map<String, InputSchemaPayload> inputsSchema,
        @JsonAlias({"rounding_policy", "roundingPolicy"}) RoundingPolicyPayload roundingPolicy,
        @JsonAlias({"output_type", "outputType"}) TipoSaida outputType,
        @JsonAlias({"allowed_outputs", "allowedOutputs"}) List<String> allowedOutputs
    ) {
        public String expressaoOu(String padrao) {
            return expression != null ? expression : padrao;
        }

        public Map<String, DefinicaoInput> schemaOu(Map<String, DefinicaoInput> padrao) {
            if (inputsSchema == null) {
                return padrao;
            }
            Map<String, DefinicaoInput> resultado = new HashMap<>();
            inputsSchema.forEach((k, v) -> resultado.put(k, v != null ? v.toDomain(k) : new DefinicaoInput(k, "DECIMAL", BigDecimal.ZERO, BigDecimal.TEN, true, "")));
            return resultado;
        }

        public PoliticaArredondamento politicaOu(PoliticaArredondamento padrao) {
            return roundingPolicy != null ? roundingPolicy.toDomain() : padrao;
        }

        public TipoSaida outputTypeOu(TipoSaida padrao) {
            return outputType != null ? outputType : padrao;
        }

        public List<String> allowedOutputsOu(List<String> padrao) {
            return allowedOutputs != null ? allowedOutputs : padrao;
        }
    }

    public record CriarCasoTesteRequest(
        String description,
        Map<String, BigDecimal> inputs,
        @JsonAlias({"expected_output", "expectedOutput"}) BigDecimal expectedOutput,
        @JsonAlias({"expected_text", "expectedText"}) String expectedText
    ) {
        public Map<String, BigDecimal> inputsSeguros() {
            return inputs != null ? inputs : Map.of();
        }
    }

    public record PublicarVersaoRequest(
        @JsonAlias({"published_by", "publishedBy"}) String publishedBy
    ) {
        public String autorOuPadrao() {
            return (publishedBy != null && !publishedBy.isBlank()) ? publishedBy : "sistema";
        }
    }

    public record SimularFormulaRequest(
        Map<String, BigDecimal> inputs,
        String expression,
        @JsonAlias({"rounding_policy", "roundingPolicy"}) RoundingPolicyPayload roundingPolicy
    ) {
        public Map<String, BigDecimal> inputsSeguros() {
            return inputs != null ? inputs : Map.of();
        }

        public PoliticaArredondamento politicaOpcional() {
            return roundingPolicy != null ? roundingPolicy.toDomain() : null;
        }
    }

    public record SimulacaoResponse(
        BigDecimal result,
        String resultType,
        String resultText,
        List<PassoDeCalculo> steps
    ) {
        public SimulacaoResponse(BigDecimal result, List<PassoDeCalculo> steps) {
            this(result, TipoSaida.NUMERIC.name(), null, steps);
        }

        public static SimulacaoResponse de(ResultadoAvaliacao av) {
            ValorFormula valor = av.valor();
            if (valor.isTexto()) {
                return new SimulacaoResponse(null, TipoSaida.CATEGORICAL.name(), valor.comoTexto(), av.passos());
            }
            return new SimulacaoResponse(valor.comoDecimal(), TipoSaida.NUMERIC.name(), null, av.passos());
        }
    }

    public record CalcularMetaRequest(
        Map<String, BigDecimal> inputs,
        String expression,
        @JsonAlias({"target_variable", "targetVariable"}) String targetVariable,
        @JsonAlias({"target_grade", "targetGrade"}) BigDecimal targetGrade,
        BigDecimal min,
        BigDecimal max,
        @JsonAlias({"rounding_policy", "roundingPolicy"}) RoundingPolicyPayload roundingPolicy
    ) {
        public Map<String, BigDecimal> inputsSeguros() {
            return inputs != null ? inputs : Map.of();
        }

        public PoliticaArredondamento politicaOpcional() {
            return roundingPolicy != null ? roundingPolicy.toDomain() : null;
        }
    }

    public record ExecutarFormulaRequest(
        String version,
        @JsonAlias({"context_reference", "contextReference"}) String contextReference,
        Map<String, BigDecimal> inputs
    ) {
        public String referenciaOuPadrao() {
            return (contextReference != null && !contextReference.isBlank()) ? contextReference : "sem_referencia";
        }

        public Map<String, BigDecimal> inputsSeguros() {
            return inputs != null ? inputs : Map.of();
        }
    }

    public record ExecucaoFormulaResponse(
        @JsonProperty("execution_id") String executionId,
        @JsonProperty("formula_code") String formulaCode,
        @JsonProperty("version_used") String versionUsed,
        BigDecimal result,
        String resultType,
        String resultText,
        @JsonProperty("executed_at") String executedAt
    ) {
        public static ExecucaoFormulaResponse de(FormulaExecution exec) {
            return new ExecucaoFormulaResponse(
                exec.id(),
                exec.formulaCode(),
                exec.versionUsed(),
                exec.result(),
                exec.resultType().name(),
                exec.resultText(),
                exec.executedAt()
            );
        }
    }

    public record ItemLotePayload(
        @JsonAlias({"context_reference", "contextReference"}) String contextReference,
        Map<String, BigDecimal> inputs
    ) {
        public ResultadoLoteExecucao.ItemEntradaLote toDomain() {
            return new ResultadoLoteExecucao.ItemEntradaLote(
                contextReference != null ? contextReference : "",
                inputs != null ? inputs : Map.of()
            );
        }
    }

    public record ExecutarLoteRequest(
        String version,
        List<ItemLotePayload> items
    ) {
        public List<ResultadoLoteExecucao.ItemEntradaLote> itensDominio() {
            if (items == null) {
                return List.of();
            }
            return items.stream().map(ItemLotePayload::toDomain).toList();
        }
    }

    public record ErroApiResponse(String error) {
    }
}
