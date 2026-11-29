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

public final class ErroDoMotor extends Exception {

    private ErroDoMotor(Exception causa) {
        super(causa.getMessage(), causa);
    }

    public static ErroDoMotor lexico(ErroLexico erro) {
        return new ErroDoMotor(erro);
    }

    public static ErroDoMotor parse(ErroDeParse erro) {
        return new ErroDoMotor(erro);
    }

    public static ErroDoMotor calculo(ErroDeCalculo erro) {
        return new ErroDoMotor(erro);
    }
}
