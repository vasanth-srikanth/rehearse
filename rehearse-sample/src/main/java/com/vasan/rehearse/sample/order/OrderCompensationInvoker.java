package com.vasan.rehearse.sample.order;

import com.fasterxml.jackson.databind.JsonNode;
import com.vasan.rehearse.agent.CompensationInvoker;
import com.vasan.rehearse.agent.PlanStateException;
import org.springframework.stereotype.Component;

/**
 * The domain's answer to "how do I undo this?". The library only knows the
 * name recorded on the audit row; this class knows what it means.
 */
@Component
public class OrderCompensationInvoker implements CompensationInvoker {

    private final OrderService orders;

    public OrderCompensationInvoker(OrderService orders) {
        this.orders = orders;
    }

    @Override
    public void invoke(String compensation, JsonNode args) {
        switch (compensation) {
            case "reverseRefund" -> orders.reverseRefund(
                    args.get("orderId").asLong(),
                    args.get("amount").decimalValue());
            case "" -> throw new PlanStateException("Action has no compensation");
            default -> throw new PlanStateException("Unknown compensation: " + compensation);
        }
    }
}
