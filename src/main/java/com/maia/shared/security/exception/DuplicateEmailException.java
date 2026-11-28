package com.maia.shared.security.exception;

public class DuplicateEmailException extends RuntimeException {
    public DuplicateEmailException() {
        super("El correo ya esta registrado");
    }
}
