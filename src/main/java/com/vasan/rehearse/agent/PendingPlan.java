package com.vasan.rehearse.agent;

import java.time.Instant;
import java.util.function.Supplier;

public class PendingPlan {

    public enum Status { PLANNED, APPROVED, APPLYING, APPLIED }

    private final Plan plan;
    private final Supplier<Object> action;   // the call to replay on apply

    private Status status = Status.PLANNED;
    private String approver;
    private String token;
    private Instant expiresAt;
    private Object result;

    public Long getAuditId() {
        return auditId;
    }

    public void setAuditId(Long auditId) {
        this.auditId = auditId;
    }

    private Long auditId;

    public PendingPlan(Plan plan, Supplier<Object> action) {
        this.plan = plan;
        this.action = action;
    }

    public Plan getPlan() {
        return plan;
    }

    public Supplier<Object> getAction() {
        return action;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public String getApprover() {
        return approver;
    }

    public void setApprover(String approver) {
        this.approver = approver;
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    public Object getResult() {
        return result;
    }

    public void setResult(Object result) {
        this.result = result;
    }
}