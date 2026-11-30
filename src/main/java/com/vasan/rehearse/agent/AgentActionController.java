package com.vasan.rehearse.agent;

import com.vasan.rehearse.order.OrderService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/agent/actions")
public class AgentActionController {

    private final OrderService orders;
    private final AgentRunner runner;

    public AgentActionController(OrderService orders, AgentRunner runner) {
        this.orders = orders;
        this.runner = runner;
    }

    @PostMapping("/refund")
    public ResponseEntity<Plan> refund(@RequestBody RefundRequest req,
                                       @RequestHeader("X-Agent-Id") String agentId) {
        if (req.amount() == null || req.amount().signum() <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
        Plan plan = runner.run(agentId, "refundOrder", Risk.HIGH, Mode.PLAN,
                () -> orders.refundOrder(req.orderId(), req.amount()));
        return ResponseEntity.accepted().body(plan);
    }
}