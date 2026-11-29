package com.gradeengine.engine.interpreter;

import com.gradeengine.api.*;
import com.gradeengine.engine.ast.*;
import com.gradeengine.engine.functions.*;
import com.gradeengine.engine.io.*;
import com.gradeengine.engine.lexer.*;
import com.gradeengine.engine.parser.*;
import com.gradeengine.engine.validator.*;
import com.gradeengine.formula.application.*;
import com.gradeengine.formula.config.*;
import com.gradeengine.formula.domain.*;
import com.gradeengine.formula.infrastructure.persistence.*;

public sealed class ErroDeCalculo extends Exception {

    private ErroDeCalculo(String mensagem) {
        super(mensagem);
    }

    public static final class VariavelInexistente extends ErroDeCalculo {
        private final String variavel;

        public VariavelInexistente(String variavel) {
            super("A fórmula faz referência à avaliação '" + variavel + "' que não existe");
            this.variavel = variavel;
        }

        public String variavel() {
            return variavel;
        }
    }

    public static final class FuncaoInvalida extends ErroDeCalculo {
        public FuncaoInvalida() {
            super("Função inválida");
        }
    }

    public static final class DivisaoPorZero extends ErroDeCalculo {
        public DivisaoPorZero() {
            super("Divisão por zero");
        }
    }

    public static final class ImpossivelAvaliar extends ErroDeCalculo {
        public ImpossivelAvaliar() {
            super("Não foi possivel avaliar expressão");
        }
    }
}
