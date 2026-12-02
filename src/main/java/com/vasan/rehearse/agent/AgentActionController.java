package com.vasan.rehearse.agent;

import com.vasan.rehearse.audit.AuditLog;
import com.vasan.rehearse.audit.AuditService;
import com.vasan.rehearse.order.OrderService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping
public class AgentActionController {

    private final OrderService orders;
    private final AgentRunner runner;
    private final PlanStore store;
    private final AuditService auditService;

    public AgentActionController(OrderService orders, AgentRunner runner, PlanStore store, AuditService auditService) {
        this.orders = orders;
        this.runner = runner;
        this.store = store;
        this.auditService = auditService;
    }

    @PostMapping("/agent/actions/refund")
    public ResponseEntity<Plan> refund(@RequestBody RefundRequest req,
                                       @RequestHeader("X-Agent-Id") String agentId) {
        if (req.amount() == null || req.amount().signum() <= 0)
            throw new IllegalArgumentException("amount must be positive");

        var exec = runner.run(agentId, "refundOrder", Risk.HIGH, Mode.PLAN,
                () -> orders.refundOrder(req.orderId(), req.amount()));

        // store a *fresh* call for when the human approves
        store.put(new PendingPlan(exec.plan(),
                () -> orders.refundOrder(req.orderId(), req.amount())));

        return ResponseEntity.accepted().body(exec.plan());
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
            var auditRef = new java.util.concurrent.atomic.AtomicReference<AuditLog>();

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