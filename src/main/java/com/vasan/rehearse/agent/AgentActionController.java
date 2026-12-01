package com.vasan.rehearse.agent;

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

    public AgentActionController(OrderService orders, AgentRunner runner, PlanStore store) {
        this.orders = orders;
        this.runner = runner;
        this.store = store;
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
            return Map.of("planId", planId, "status", "APPLIED", "result", p.getResult());
        }
        try {
            var exec = runner.run(p.getPlan(), Mode.APPLY, p.getAction());
            store.markApplied(p, exec.result());
            return Map.of("planId", planId, "status", "APPLIED", "result", exec.result());
        } catch (RuntimeException e) {
            store.markFailed(p);
            throw e;
        }
    }
}