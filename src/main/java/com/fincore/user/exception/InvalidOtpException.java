package com.fincore.user.exception;

public class InvalidOtpException extends RuntimeException {

    public InvalidOtpException() {
        super("Verification code is invalid or expired.");
    }
}
