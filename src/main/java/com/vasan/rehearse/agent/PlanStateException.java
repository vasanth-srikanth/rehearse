package com.vasan.rehearse.agent;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class PlanStateException extends RuntimeException {
    public PlanStateException(String message) { super(message); }
}