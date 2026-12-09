package com.fincore.common.web;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletRequestEvent;
import jakarta.servlet.ServletRequestListener;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;

import java.util.concurrent.TimeUnit;

@Component
class RequestCompletionLogger implements ServletRequestListener {

    private static final Logger LOGGER = LoggerFactory.getLogger(RequestCompletionLogger.class);
    private static final String COMPLETION_ATTRIBUTE = RequestCompletionLogger.class.getName();

    static Completion begin(HttpServletRequest request, HttpServletResponse response, String requestId) {
        Completion completion = new Completion(requestId, request.getMethod(), response);
        request.setAttribute(COMPLETION_ATTRIBUTE, completion);
        return completion;
    }

    @Override
    public void requestDestroyed(ServletRequestEvent event) {
        // The container has finished any error dispatch, so the response status is final.
        ServletRequest request = event.getServletRequest();
        if (request.getAttribute(COMPLETION_ATTRIBUTE) instanceof Completion completion) {
            request.removeAttribute(COMPLETION_ATTRIBUTE);
            completion.log(request);
        }
    }

    static final class Completion {

        private final String requestId;
        private final String method;
        private final HttpServletResponse response;
        private final long startedAt = System.nanoTime();

        private String route = "-";
        private String exceptionType = "-";

        private Completion(String requestId, String method, HttpServletResponse response) {
            this.requestId = requestId;
            this.method = method;
            this.response = response;
        }

        void recordRoute(HttpServletRequest request) {
            if (request.getAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE) instanceof HandlerMethod
                    && request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE) instanceof String pattern) {
                route = pattern;
            }
        }

        void recordFailure(Throwable exception) {
            exceptionType = NestedExceptionUtils.getMostSpecificCause(exception).getClass().getName();
        }

        private void log(ServletRequest request) {
            if (request.getAttribute(RequestDispatcher.ERROR_EXCEPTION) instanceof Throwable exception) {
                recordFailure(exception);
            }

            long durationMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt);
            LOGGER.info("requestId={} method={} route={} status={} durationMs={} exception={}",
                    requestId, method, route, response.getStatus(), durationMs, exceptionType);
        }
    }
}
