package com.vasan.rehearse.sample.demo;

import java.math.BigDecimal;

public record RefundRequest(long orderId, BigDecimal amount) {
}
