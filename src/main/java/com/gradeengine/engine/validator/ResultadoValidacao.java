package com.gradeengine.engine.validator;

import java.util.Collections;
import java.util.Set;

/**
 * Resultado de validar uma fórmula sem avaliá-la -- pensado para o
 * momento de cadastro (quem está configurando a fórmula quer saber se ela
 * é válida e, se não for, por quê, sem precisar de try/catch).
 */
public sealed interface ResultadoValidacao {

    boolean valida();

    record Valida(String descricao, Set<String> variaveis, TipoValor tipoSaida) implements ResultadoValidacao {
        public Valida(String descricao) {
            this(descricao, Collections.emptySet(), TipoValor.NUMERIC);
        }

        public Valida(String descricao, Set<String> variaveis) {
            this(descricao, variaveis, TipoValor.NUMERIC);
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
