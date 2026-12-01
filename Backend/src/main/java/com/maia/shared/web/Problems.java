package com.maia.shared.web;

import java.net.URI;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;

/** Formato unico de error de la API: ProblemDetail (RFC 9457) y, si aplica, errors = {campo: [mensajes]}. */
public final class Problems {

    private Problems() {
    }

    public static ProblemDetail of(HttpStatusCode status, String detail) {
        return ProblemDetail.forStatusAndDetail(status, detail);
    }

    public static ProblemDetail of(HttpStatusCode status, String detail, Map<String, List<String>> errors) {
        ProblemDetail problem = of(status, detail);
        problem.setProperty("errors", errors);
        return problem;
    }

    /** Para las respuestas que se escriben fuera de Spring MVC (filtros de seguridad). */
    public static ProblemDetail ofPath(HttpStatusCode status, String detail, String path) {
        ProblemDetail problem = of(status, detail);
        problem.setInstance(URI.create(path));
        return problem;
    }
}
