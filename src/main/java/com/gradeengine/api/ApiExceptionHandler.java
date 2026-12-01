package com.gradeengine.api;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Tradução centralizada de exceções de negócio e contrato para respostas HTTP da API.
 */
@RestControllerAdvice(assignableTypes = FormulaController.class)
public class ApiExceptionHandler {

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<FormulaDtos.ErroApiResponse> tratarArgumentoInvalido(IllegalArgumentException erro) {
        return ResponseEntity
            .status(HttpStatus.BAD_REQUEST)
            .body(new FormulaDtos.ErroApiResponse(erro.getMessage()));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<FormulaDtos.ErroApiResponse> tratarRegraDeEstado(IllegalStateException erro) {
        return ResponseEntity
            .status(HttpStatus.UNPROCESSABLE_ENTITY)
            .body(new FormulaDtos.ErroApiResponse(erro.getMessage()));
    }
}
