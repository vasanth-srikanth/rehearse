package com.vasan.rehearse.agent;

import java.math.BigDecimal;

public record RefundRequest(long orderId, BigDecimal amount) {}