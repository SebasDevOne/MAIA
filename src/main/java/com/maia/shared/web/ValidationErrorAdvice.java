package com.maia.shared.web;

import com.maia.shared.security.RegistrationController;
import com.maia.shared.security.RegistrationService.DuplicateEmailException;
import com.maia.ticket.application.TicketCreationService.InactiveRequesterException;
import com.maia.ticket.infrastructure.adapter.in.web.TicketController;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(assignableTypes = {RegistrationController.class, TicketController.class})
public class ValidationErrorAdvice {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail onInvalidFields(MethodArgumentNotValidException ex) {
        Map<String, List<String>> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(error ->
                errors.computeIfAbsent(error.getField(), key -> new ArrayList<>()).add(error.getDefaultMessage()));
        ProblemDetail body = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Hay campos invalidos");
        body.setProperty("errors", errors);
        return body;
    }

    @ExceptionHandler(DuplicateEmailException.class)
    ProblemDetail onDuplicateEmail(DuplicateEmailException ex) {
        ProblemDetail body = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        body.setProperty("errors", Map.of("email", List.of(ex.getMessage())));
        return body;
    }

    @ExceptionHandler(InactiveRequesterException.class)
    ProblemDetail onInactiveRequester(InactiveRequesterException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
    }
}
