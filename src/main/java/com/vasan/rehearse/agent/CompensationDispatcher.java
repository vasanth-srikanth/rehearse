package com.vasan.rehearse.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.vasan.rehearse.order.OrderService;
import org.springframework.stereotype.Component;

@Component
public class CompensationDispatcher {

    private final OrderService orders;

    public CompensationDispatcher(OrderService orders) {
        this.orders = orders;
    }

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