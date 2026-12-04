package com.ghostteam.findetect;

final class PasswordError extends RuntimeException {
    final String code;
    final int status;
    final int retry;
    PasswordError(String code,int status,int retry) {
        super(code);
        this.code=code;
        this.status=status;
        this.retry=retry;
    }
}
