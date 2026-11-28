package com.maia.administration.infrastructure.adapter.in.web;

import com.maia.ticket.infrastructure.adapter.in.web.MyTicketsController;
import com.maia.administration.application.exception.ConflictException;
import com.maia.administration.application.exception.ResourceNotFoundException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Traduce los errores de los modulos de administracion, SLA y consulta de tickets a respuestas HTTP claras
 * (404, 409, 400) en lugar de un 500 generico. Esta acotado a esos paquetes para no cambiar lo que ya responden
 * los modulos de los demas (agente y autenticacion tienen sus propios manejadores).
 */
@RestControllerAdvice(basePackages = {"com.maia.administration", "com.maia.sla"},
        assignableTypes = MyTicketsController.class)
class AdministrationExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(AdministrationExceptionHandler.class);

    @ExceptionHandler(ResourceNotFoundException.class)
    ProblemDetail onNotFound(ResourceNotFoundException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(ConflictException.class)
    ProblemDetail onConflict(ConflictException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
    }

    /** Reglas de dominio (formato, rangos): el cliente envio un dato invalido. */
    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail onInvalidArgument(IllegalArgumentException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    /** Validacion de Bean Validation: devuelve el error de cada campo. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail onInvalidBody(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(error -> errors.putIfAbsent(error.getField(), error.getDefaultMessage()));
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Hay campos con datos invalidos");
        problem.setProperty("errors", errors);
        return problem;
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    ProblemDetail onUnreadable(Exception ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "La solicitud tiene un formato invalido");
    }

    /** Red de seguridad ante una carrera: dos solicitudes crean el mismo dato unico a la vez. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail onIntegrity(DataIntegrityViolationException ex) {
        log.warn("Violacion de integridad en la base de datos", ex);
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "El dato ya existe o esta siendo usado por otro registro");
    }
}
