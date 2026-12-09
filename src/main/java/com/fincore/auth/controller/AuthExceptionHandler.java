package com.fincore.auth.controller;

import com.fincore.auth.exception.InvalidCredentialsException;
import com.fincore.common.response.ApiProblems;
import com.fincore.user.exception.UserAlreadyExistsException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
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
}
