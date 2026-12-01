package com.maia.shared.security.exception;

import com.maia.shared.error.ConflictException;

public class DuplicateEmailException extends ConflictException {
    public DuplicateEmailException() {
        super("El correo ya esta registrado", "email");
    }
}
