package com.vasan.rehearse.autoconfigure.web;

import com.vasan.rehearse.agent.*;
import com.vasan.rehearse.audit.AuditLog;
import com.vasan.rehearse.audit.AuditService;
import com.vasan.rehearse.autoconfigure.PlanService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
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
    private final PlanService plans;

    public PlanController(PlanStore store, AgentRunner runner, AuditService auditService, PlanService plans) {
        this.store = store;
        this.runner = runner;
        this.auditService = auditService;
        this.plans = plans;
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

    @PostMapping("/plans")
    public ResponseEntity<Plan> create(@RequestBody CreatePlanRequest req,
                                       @RequestHeader(value = "X-Agent-Id", defaultValue = "anonymous") String agentId) {
        return ResponseEntity.accepted().body(plans.plan(req.action(), req.args(), agentId));
    }

    @GetMapping("/actions")
    public List<Map<String, Object>> actions() {
        return plans.describe();
    }

    @GetMapping("/plans/{planId}")
    public Map<String, Object> get(@PathVariable String planId) {
        PendingPlan p = plans.find(planId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("planId", planId);
        out.put("status", p.getStatus().name());
        out.put("plan", p.getPlan());
        out.put("auditId", p.getAuditId());
        return out;
    }
}
