package com.gradeengine.engine.lexer;

import com.gradeengine.api.*;
import com.gradeengine.engine.ast.*;
import com.gradeengine.engine.functions.*;
import com.gradeengine.engine.interpreter.*;
import com.gradeengine.engine.io.*;
import com.gradeengine.engine.parser.*;
import com.gradeengine.engine.validator.*;
import com.gradeengine.formula.application.*;
import com.gradeengine.formula.config.*;
import com.gradeengine.formula.domain.*;
import com.gradeengine.formula.infrastructure.persistence.*;

public sealed class ErroLexico extends Exception {

    private ErroLexico(String mensagem) {
        super(mensagem);
    }

    public static final class CaractereInvalido extends ErroLexico {
        public CaractereInvalido(String caractere) {
            super("Caractere inválido na fórmula: '" + caractere + "'");
        }
    }

    public static final class MultiplosPontos extends ErroLexico {
        public MultiplosPontos(String mensagem) {
            super(mensagem);
        }
    }

    public static final class NumeroInvalido extends ErroLexico {
        public NumeroInvalido(String mensagem) {
            super("Número inválido na fórmula: " + mensagem);
        }
    }
}
