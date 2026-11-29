package com.gradeengine.engine.validator;

import com.gradeengine.api.*;
import com.gradeengine.engine.ast.*;
import com.gradeengine.engine.functions.*;
import com.gradeengine.engine.interpreter.*;
import com.gradeengine.engine.io.*;
import com.gradeengine.engine.lexer.*;
import com.gradeengine.engine.parser.*;
import com.gradeengine.formula.application.*;
import com.gradeengine.formula.config.*;
import com.gradeengine.formula.domain.*;
import com.gradeengine.formula.infrastructure.persistence.*;

import java.util.Collections;
import java.util.Set;

/**
 * Resultado de validar uma fórmula sem avaliá-la -- pensado para o
 * momento de cadastro (quem está configurando a fórmula quer saber se ela
 * é válida e, se não for, por quê, sem precisar de try/catch).
 */
public sealed interface ResultadoValidacao {

    boolean valida();

    record Valida(String descricao, Set<String> variaveis) implements ResultadoValidacao {
        public Valida(String descricao) {
            this(descricao, Collections.emptySet());
        }

        @Override
        public boolean valida() {
            return true;
        }
    }

    record Invalida(String mensagemDeErro) implements ResultadoValidacao {
        @Override
        public boolean valida() {
            return false;
        }
    }
}
