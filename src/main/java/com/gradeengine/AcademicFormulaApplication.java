package com.gradeengine;

import com.gradeengine.engine.interpreter.GradeEngine;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class AcademicFormulaApplication {

    public static void main(String[] args) {
        SpringApplication.run(AcademicFormulaApplication.class, args);
    }

    @Bean
    public GradeEngine gradeEngine() {
        return new GradeEngine();
    }
}
