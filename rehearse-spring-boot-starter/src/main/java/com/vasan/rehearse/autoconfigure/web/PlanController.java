package com.vasan.rehearse.autoconfigure.web;

import com.vasan.rehearse.agent.AgentRunner;
import com.vasan.rehearse.agent.ApplyRequest;
import com.vasan.rehearse.agent.ApproveRequest;
import com.vasan.rehearse.agent.Mode;
import com.vasan.rehearse.agent.PendingPlan;
import com.vasan.rehearse.agent.PlanStore;
import com.vasan.rehearse.audit.AuditLog;
import com.vasan.rehearse.audit.AuditService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The human side of the flow: approve a plan, then apply it exactly once.
 *
 * <p>Deliberately separate from plan creation — an agent may create a plan,
 * but it must not be able to approve or apply one.
 */
@RestController
public class PlanController {

    private final PlanStore store;
    private final AgentRunner runner;
    private final AuditService auditService;

    public PlanController(PlanStore store, AgentRunner runner, AuditService auditService) {
        this.store = store;
        this.runner = runner;
        this.auditService = auditService;
    }

    @PostMapping("/plans/{planId}/approve")
    public Map<String, Object> approve(@PathVariable String planId,
                                       @RequestBody ApproveRequest req) {
        PendingPlan p = store.approve(planId, req.approver());
        return Map.of("planId", planId, "token", p.getToken(), "expiresAt", p.getExpiresAt());
    }

    @PostMapping("/plans/{planId}/apply")
    public Map<String, Object> apply(@PathVariable String planId,
                                     @RequestBody ApplyRequest req) {
        PendingPlan p = store.beginApply(planId, req.token());

        if (p.getStatus() == PendingPlan.Status.APPLIED) {      // idempotent replay
            return Map.of("planId", planId, "status", "APPLIED",
                    "auditId", p.getAuditId(), "result", p.getResult());
        }

        try {
            var auditRef = new AtomicReference<AuditLog>();

            var exec = runner.run(p.getPlan(), Mode.APPLY, () -> {
                Object result = p.getAction().get();
                auditRef.set(auditService.recordApply(p.getPlan(), p.getApprover()));
                return result;
            });

            p.setAuditId(auditRef.get().getId());
            store.markApplied(p, exec.result());

            return Map.of("planId", planId, "status", "APPLIED",
                    "auditId", auditRef.get().getId(), "result", exec.result());
        } catch (RuntimeException e) {
            store.markFailed(p);
            throw e;
        }
    }
}
