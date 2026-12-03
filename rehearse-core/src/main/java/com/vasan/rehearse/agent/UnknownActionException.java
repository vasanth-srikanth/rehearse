package com.vasan.rehearse.agent;

public class UnknownActionException extends RuntimeException {
    public UnknownActionException(String action) {
        super("Unknown action " + action);
    }
}