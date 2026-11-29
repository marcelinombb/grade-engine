package com.gradeengine;

import com.gradeengine.api.*;
import com.gradeengine.engine.ast.*;
import com.gradeengine.engine.functions.*;
import com.gradeengine.engine.interpreter.*;
import com.gradeengine.engine.io.*;
import com.gradeengine.engine.lexer.*;
import com.gradeengine.engine.parser.*;
import com.gradeengine.engine.validator.*;
import com.gradeengine.formula.application.*;
import com.gradeengine.formula.config.*;
import com.gradeengine.formula.domain.*;
import com.gradeengine.formula.infrastructure.persistence.*;

public final class Main {

    public static void main(String[] args) {
        String formula = "max(10, 5, 8, 26)";

        ContextoDeCalculo contexto = new ContextoDeCalculo();
        contexto.adicionar("P1", 10.0);

        GradeEngine engine = new GradeEngine();

        try {
            System.out.println("descrição: " + engine.validar(formula));
            System.out.println("avaliação: " + engine.avaliar(formula, contexto));
        } catch (ErroDoMotor erro) {
            System.err.println("Erro ao processar fórmula: " + erro.getMessage());
        }
    }
}
