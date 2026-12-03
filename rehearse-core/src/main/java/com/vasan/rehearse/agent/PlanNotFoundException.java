package com.vasan.rehearse.agent;


public class PlanNotFoundException extends RuntimeException {
    public PlanNotFoundException(String planId) { super("Unknown plan " + planId); }
}