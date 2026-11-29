package com.gradeengine.engine.io;

import com.gradeengine.api.*;
import com.gradeengine.engine.ast.*;
import com.gradeengine.engine.functions.*;
import com.gradeengine.engine.interpreter.*;
import com.gradeengine.engine.lexer.*;
import com.gradeengine.engine.parser.*;
import com.gradeengine.engine.validator.*;
import com.gradeengine.formula.application.*;
import com.gradeengine.formula.config.*;
import com.gradeengine.formula.domain.*;
import com.gradeengine.formula.infrastructure.persistence.*;

/**
 * Falha ao interpretar o arquivo/payload de entrada (CSV ou JSON) em si --
 * coluna ausente, JSON malformado, valor não numérico onde se esperava uma
 * nota. Deliberadamente separado de ErroDoMotor: aqui o problema é o
 * formato dos dados, não a fórmula nem o cálculo.
 */
public final class ErroDeLeituraDeDados extends Exception {
    public ErroDeLeituraDeDados(String mensagem) {
        super(mensagem);
    }

    public ErroDeLeituraDeDados(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
