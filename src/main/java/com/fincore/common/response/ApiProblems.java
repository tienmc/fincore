package com.fincore.common.response;

import com.fincore.common.web.RequestIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;

public final class ApiProblems {

    private ApiProblems() {
    }

    public static ProblemDetail create(HttpServletRequest request, HttpStatusCode status, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        if (request.getAttribute(RequestIdFilter.REQUEST_ATTRIBUTE) instanceof String requestId) {
            problem.setProperty("requestId", requestId);
        }
        return problem;
    }
}
