package com.fincore.common.web;

import com.fincore.common.response.ApiProblems;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ApiErrorController implements ErrorController {

    @RequestMapping("${spring.web.error.path:${error.path:/error}}")
    public ResponseEntity<ProblemDetail> error(HttpServletRequest request) {
        HttpStatusCode status = errorStatus(request);
        String detail;
        if (status.is5xxServerError()) {
            detail = "An unexpected error occurred.";
        } else if (status.value() == HttpStatus.NOT_FOUND.value()) {
            detail = "The requested resource was not found.";
        } else {
            detail = "The request could not be processed.";
        }

        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(ApiProblems.create(request, status, detail));
    }

    private HttpStatusCode errorStatus(HttpServletRequest request) {
        if (request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE) instanceof Integer status
                && status >= 400 && status <= 599) {
            return HttpStatusCode.valueOf(status);
        }
        return HttpStatus.INTERNAL_SERVER_ERROR;
    }
}
