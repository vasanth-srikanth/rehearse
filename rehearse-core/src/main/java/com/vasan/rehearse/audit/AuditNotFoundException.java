package com.vasan.rehearse.audit;


public class AuditNotFoundException extends RuntimeException {
    public AuditNotFoundException(long id) { super("Unknown audit row " + id); }
}
