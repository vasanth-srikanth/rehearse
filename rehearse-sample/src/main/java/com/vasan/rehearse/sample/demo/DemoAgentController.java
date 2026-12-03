package com.vasan.rehearse.sample.demo;

import com.vasan.rehearse.agent.AgentRunner;
import com.vasan.rehearse.agent.Mode;
import com.vasan.rehearse.agent.PendingPlan;
import com.vasan.rehearse.agent.Plan;
import com.vasan.rehearse.agent.PlanStore;
import com.vasan.rehearse.agent.Risk;
import com.vasan.rehearse.sample.order.OrderService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * A sample "agent endpoint". A real agent would reach the same code through
 * an MCP tool or its own HTTP client; the point is that it can only create a
 * plan here, never approve or apply one.
 */
@RestController
@RequestMapping("/agent/actions")
public class DemoAgentController {

    private final OrderService orders;
    private final AgentRunner runner;
    private final PlanStore store;

    public DemoAgentController(OrderService orders, AgentRunner runner, PlanStore store) {
        this.orders = orders;
        this.runner = runner;
        this.store = store;
    }

    @PostMapping("/refund")
    public ResponseEntity<Plan> refund(@RequestBody RefundRequest req,
                                       @RequestHeader("X-Agent-Id") String agentId) {
        if (req.amount() == null || req.amount().signum() <= 0)
            throw new IllegalArgumentException("amount must be positive");

        var exec = runner.run(agentId, "refundOrder", Risk.HIGH, Mode.PLAN,
                () -> orders.refundOrder(req.orderId(), req.amount()));

        // store a fresh call for when the human approves
        store.put(new PendingPlan(exec.plan(),
                () -> orders.refundOrder(req.orderId(), req.amount())));

        return ResponseEntity.accepted().body(exec.plan());
    }
}
