package com.vasan.rehearse.agent;


public class InvalidTokenException extends RuntimeException {
    public InvalidTokenException() { super("Invalid or missing approval token"); }
}