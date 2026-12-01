package com.maia.shared.web;

import com.maia.shared.error.ApiException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Ultima red de errores de toda la API. Cualquier modulo puede declarar un manejador mas especifico (en su
 * controlador o en un @RestControllerAdvice con mayor prioridad); lo que nadie atrape sale de aqui con el mismo formato.
 */
@RestControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE)
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final String INVALID_FIELDS = "Hay campos con datos invalidos";
    private static final String INVALID_FORMAT = "La solicitud tiene un formato invalido";

    @ExceptionHandler(ApiException.class)
    ProblemDetail onApiError(ApiException ex) {
        HttpStatus status = HttpStatus.valueOf(ex.status());
        return ex.field() == null
                ? Problems.of(status, ex.getMessage())
                : Problems.of(status, ex.getMessage(), Map.of(ex.field(), List.of(ex.getMessage())));
    }

    /** Red de seguridad ante una carrera: dos solicitudes crean el mismo dato unico a la vez. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail onIntegrity(DataIntegrityViolationException ex) {
        log.warn("Violacion de integridad en la base de datos", ex);
        return Problems.of(HttpStatus.CONFLICT, "El dato ya existe o esta siendo usado por otro registro");
    }

    @ExceptionHandler(AccessDeniedException.class)
    ProblemDetail onAccessDenied(AccessDeniedException ex) {
        return Problems.of(HttpStatus.FORBIDDEN, "No tienes permiso para esta accion");
    }

    @ExceptionHandler(AuthenticationException.class)
    ProblemDetail onUnauthenticated(AuthenticationException ex) {
        return Problems.of(HttpStatus.UNAUTHORIZED, "Debes iniciar sesion");
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail onUnexpected(Exception ex) {
        log.error("Error no controlado", ex);
        return Problems.of(HttpStatus.INTERNAL_SERVER_ERROR, "Ocurrio un error inesperado");
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, List<String>> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(error ->
                errors.computeIfAbsent(error.getField(), key -> new ArrayList<>()).add(error.getDefaultMessage()));
        return handleExceptionInternal(ex, Problems.of(status, INVALID_FIELDS, errors), headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return handleExceptionInternal(ex, Problems.of(status, INVALID_FORMAT), headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException ex, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        return handleExceptionInternal(ex, Problems.of(status, INVALID_FORMAT), headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleMissingServletRequestParameter(MissingServletRequestParameterException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail body = Problems.of(status, "Falta el parametro obligatorio: " + ex.getParameterName());
        return handleExceptionInternal(ex, body, headers, status, request);
    }
}
