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

public enum TipoToken {
    NUMERO,
    IDENTIFICADOR,
    MAIS,
    MENOS,
    ASTERISCO,
    BARRA,
    PARENTESE_ESQ,
    PARENTESE_DIR,
    VIRGULA,
    MAIOR,
    MENOR,
    MAIOR_IGUAL,
    MENOR_IGUAL,
    IGUAL,
    DIFERENTE,
    E,
    OU,
    NAO,
    DEFINIR,
    RETORNAR,
    ENTAO,
    SENAO,
    FIM
}
