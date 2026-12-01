package com.maia.shared.error;

/**
 * Base de los errores de negocio que se traducen a una respuesta HTTP. Es Java puro para que la capa de aplicacion
 * pueda usarla; la traduccion a ProblemDetail vive en com.maia.shared.web.GlobalExceptionHandler.
 */
public abstract class ApiException extends RuntimeException {

    private final int status;
    private final String field;

    protected ApiException(int status, String message, String field) {
        super(message);
        this.status = status;
        this.field = field;
    }

    public int status() {
        return status;
    }

    /** Campo de la solicitud al que se refiere el error, o null si es general. */
    public String field() {
        return field;
    }
}
