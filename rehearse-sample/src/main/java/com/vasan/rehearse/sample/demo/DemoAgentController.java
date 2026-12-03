package com.vasan.rehearse.sample.demo;

import com.vasan.rehearse.agent.Plan;
import com.vasan.rehearse.autoconfigure.PlanService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * A sample "agent endpoint". A real agent would reach the same code through
 * an MCP tool or its own HTTP client; the point is that it can only create a
 * plan here, never approve or apply one.
 */
@RestController
@RequestMapping("/agent/actions")
public class DemoAgentController {

    private final PlanService plans;

    public DemoAgentController(PlanService plans) {
        this.plans = plans;
    }

    @PostMapping("/refund")
    public ResponseEntity<Plan> refund(@RequestBody RefundRequest req,
                                       @RequestHeader("X-Agent-Id") String agentId) {
        Map<String, Object> args = new HashMap<>();     // not Map.of: amount may be null
        args.put("orderId", req.orderId());
        args.put("amount", req.amount());
        return ResponseEntity.accepted().body(plans.plan("refundOrder", args, agentId));
    }
}
