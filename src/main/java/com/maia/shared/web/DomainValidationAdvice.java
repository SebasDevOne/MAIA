package com.maia.shared.web;

import com.maia.ticket.infrastructure.adapter.in.web.MyTicketsController;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * En estos controladores las reglas de dominio (formato, rangos) lanzan IllegalArgumentException y significan que el
 * cliente envio un dato invalido. En el resto de la aplicacion sigue siendo un error interno.
 */
@RestControllerAdvice(basePackages = {"com.maia.administration", "com.maia.sla"},
        assignableTypes = MyTicketsController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
class DomainValidationAdvice {

    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail onInvalidArgument(IllegalArgumentException ex) {
        return Problems.of(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    /**
     * Estas excepciones suelen tener como causa una IllegalArgumentException: sin este manejador, el de arriba las
     * atraparia por la causa y devolveria un mensaje tecnico.
     */
    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    ProblemDetail onUnreadable(Exception ex) {
        return Problems.of(HttpStatus.BAD_REQUEST, "La solicitud tiene un formato invalido");
    }
}
