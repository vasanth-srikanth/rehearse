package com.vasan.rehearse.sample.order;

import com.vasan.rehearse.agent.AgentAction;
import com.vasan.rehearse.agent.Risk;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.vasan.rehearse.agent.Compensates;

import java.math.BigDecimal;
import java.time.Instant;

@Service
public class OrderService {

    private final com.vasan.rehearse.sample.order.OrderRepository orders;
    private final WalletRepository wallets;
    private final RefundRepository refunds;

    public OrderService(OrderRepository orders, WalletRepository wallets, RefundRepository refunds) {
        this.orders = orders;
        this.wallets = wallets;
        this.refunds = refunds;
    }

    @Transactional
    @AgentAction(risk = Risk.HIGH, entity = Order.class,
            idParam = "orderId", alsoSnapshot = { Wallet.class },
            compensation = "reverseRefund")
    public Refund refundOrder(long orderId, BigDecimal amount) {

        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }

        Order order = orders.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown order " + orderId));

        if (order.getStatus() != OrderStatus.PAID) {
            throw new IllegalStateException("Order " + orderId + " is not refundable");
        }

        order.setStatus(OrderStatus.REFUNDED);

        Wallet wallet = wallets.findById(1L)
                .orElseThrow(() -> new IllegalStateException("Demo wallet missing"));

        wallet.setBalance(wallet.getBalance().subtract(amount));

        return refunds.save(new Refund(orderId, amount, Instant.now()));
    }

    @Transactional
    @Compensates("reverseRefund")
    public void reverseRefund(long orderId, BigDecimal amount) {
        Order order = orders.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown order " + orderId));

        if (order.getStatus() != OrderStatus.REFUNDED) {
            throw new IllegalStateException("Order " + orderId + " is not refunded");
        }

        order.setStatus(OrderStatus.PAID);

        Wallet wallet = wallets.findById(1L).orElseThrow();
        wallet.setBalance(wallet.getBalance().add(amount));
    }
}