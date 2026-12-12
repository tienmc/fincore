package com.fincore.auth.controller;

import com.fincore.auth.exception.InvalidCredentialsException;
import com.fincore.common.response.ApiProblems;
import com.fincore.email.service.EmailDeliveryException;
import com.fincore.user.exception.InvalidOtpException;
import com.fincore.user.exception.OtpRateLimitException;
import com.fincore.user.exception.UserAlreadyExistsException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class AuthExceptionHandler {

    @ExceptionHandler(UserAlreadyExistsException.class)
    public ProblemDetail handleUserAlreadyExists(UserAlreadyExistsException exception, HttpServletRequest request) {
        return ApiProblems.create(request, HttpStatus.CONFLICT, exception.getMessage());
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ProblemDetail handleInvalidCredentials(InvalidCredentialsException exception, HttpServletRequest request) {
        return ApiProblems.create(request, HttpStatus.UNAUTHORIZED, exception.getMessage());
    }

    @ExceptionHandler(InvalidOtpException.class)
    public ProblemDetail handleInvalidOtp(InvalidOtpException exception, HttpServletRequest request) {
        return ApiProblems.create(request, HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler(OtpRateLimitException.class)
    public ResponseEntity<ProblemDetail> handleOtpRateLimit(OtpRateLimitException exception,
                                                            HttpServletRequest request) {
        ProblemDetail problem = ApiProblems.create(request, HttpStatus.TOO_MANY_REQUESTS, exception.getMessage());
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, Long.toString(exception.getRetryAfterSeconds()))
                .cacheControl(CacheControl.noStore())
                .body(problem);
    }

    @ExceptionHandler(EmailDeliveryException.class)
    public ProblemDetail handleEmailDelivery(EmailDeliveryException exception, HttpServletRequest request) {
        return ApiProblems.create(request, HttpStatus.SERVICE_UNAVAILABLE, exception.getMessage());
    }
}
