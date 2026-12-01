package com.vasan.rehearse.agent;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class PlanStore {

    private final Map<String, PendingPlan> plans = new ConcurrentHashMap<>();

    public void put(PendingPlan pending) {
        plans.put(pending.getPlan().getPlanId(), pending);
    }

    public PendingPlan get(String planId) {
        PendingPlan p = plans.get(planId);
        if (p == null) throw new PlanNotFoundException(planId);
        return p;
    }

    public PendingPlan approve(String planId, String approver) {
        PendingPlan p = get(planId);
        synchronized (p) {
            if (p.getStatus() != PendingPlan.Status.PLANNED)
                throw new PlanStateException("Plan is already " + p.getStatus());

            p.setApprover(approver);
            p.setToken(UUID.randomUUID().toString());
            p.setExpiresAt(Instant.now().plusSeconds(600));   // 10-minute window
            p.setStatus(PendingPlan.Status.APPROVED);
            return p;
        }
    }

    public PendingPlan beginApply(String planId, String token) {
        PendingPlan p = get(planId);
        synchronized (p) {
            if (p.getStatus() == PendingPlan.Status.APPLIED) return p;   // idempotent replay
            if (p.getStatus() == PendingPlan.Status.APPLYING)
                throw new PlanStateException("Apply already in progress");
            if (p.getStatus() != PendingPlan.Status.APPROVED)
                throw new PlanStateException("Plan is " + p.getStatus());
            if (token == null || !token.equals(p.getToken()))
                throw new InvalidTokenException();
            if (Instant.now().isAfter(p.getExpiresAt()))
                throw new PlanStateException("Approval expired");
            p.setStatus(PendingPlan.Status.APPLYING);
            return p;
        }
    }

    public void markApplied(PendingPlan p, Object result) {
        synchronized (p) {
            p.setResult(result);
            p.setStatus(PendingPlan.Status.APPLIED);
        }
    }

    public void markFailed(PendingPlan p) {
        synchronized (p) {
            p.setStatus(PendingPlan.Status.APPROVED);   // allow a retry
        }
    }

    public void clear() { plans.clear(); }             // handy for tests
}