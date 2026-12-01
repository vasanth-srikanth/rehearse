package com.vasan.rehearse.agent;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class StalePlanException extends RuntimeException {
    public StalePlanException(String message) { super(message); }
}