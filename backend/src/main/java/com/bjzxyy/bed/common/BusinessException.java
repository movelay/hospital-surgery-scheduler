package com.bjzxyy.bed.common;

import lombok.Getter;

@Getter
public class BusinessException extends RuntimeException {
    private final int status;
    private final String error;
    private final Object payload;

    public BusinessException(int status, String error, String message) {
        this(status, error, message, null);
    }

    public BusinessException(int status, String error, String message, Object payload) {
        super(message);
        this.status = status;
        this.error = error;
        this.payload = payload;
    }
}
