package com.vasan.rehearse.autoconfigure.web;

import com.vasan.rehearse.agent.InvalidTokenException;
import com.vasan.rehearse.agent.PlanNotFoundException;
import com.vasan.rehearse.agent.PlanStateException;
import com.vasan.rehearse.agent.StalePlanException;
import com.vasan.rehearse.audit.AuditNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import com.vasan.rehearse.agent.UnknownActionException;

import java.util.Map;

/**
 * Turns the library's transport-neutral exceptions into HTTP status codes.
 * Core does not know what HTTP is; this is the only place that does.
 */
@RestControllerAdvice
public class RehearseExceptionHandler {

    @ExceptionHandler({PlanNotFoundException.class, AuditNotFoundException.class, UnknownActionException.class})
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Map<String, Object> notFound(RuntimeException e) {
        return body("not_found", e.getMessage());
    }

    @ExceptionHandler(InvalidTokenException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public Map<String, Object> unauthorized(InvalidTokenException e) {
        return body("unauthorized", e.getMessage());
    }

    @ExceptionHandler({PlanStateException.class, StalePlanException.class})
    @ResponseStatus(HttpStatus.CONFLICT)
    public Map<String, Object> conflict(RuntimeException e) {
        return body("conflict", e.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, Object> badRequest(IllegalArgumentException e) {
        return body("bad_request", e.getMessage());
    }

    private Map<String, Object> body(String error, String message) {
        return Map.of("error", error, "message", message == null ? "" : message);
    }
}
