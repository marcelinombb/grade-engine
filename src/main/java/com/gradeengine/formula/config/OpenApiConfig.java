package com.gradeengine.formula.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI academicFormulaOpenApi() {
        return new OpenAPI()
            .info(new Info()
                .title("Academic Formula Platform API")
                .version("0.1.0")
                .description("API REST do motor determinístico de cálculo e governança de fórmulas acadêmicas (BigDecimal, DSL Portugol, Test Harness, Memorial de Cálculo e Análise de Meta)."));
    }
}
