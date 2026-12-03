package ru.itmo.soa.spacemarine.api.exception;

import lombok.Getter;

import javax.ejb.ApplicationException;

@Getter
@ApplicationException(rollback = false)
public class ValidationException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    private final int code;

    public ValidationException(int code, String message) {
        super(message);
        this.code = code;
    }

    public ValidationException(String message) {
        this(422, message);
    }
}
