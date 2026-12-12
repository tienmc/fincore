package com.fincore.email.service;

public class EmailDeliveryException extends RuntimeException {

    public EmailDeliveryException() {
        super("Email delivery is temporarily unavailable.");
    }
}
