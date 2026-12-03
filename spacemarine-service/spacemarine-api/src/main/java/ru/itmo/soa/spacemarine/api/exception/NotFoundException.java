package ru.itmo.soa.spacemarine.api.exception;

import javax.ejb.ApplicationException;

@ApplicationException(rollback = false)
public class NotFoundException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public NotFoundException(String message) {
        super(message);
    }
}
