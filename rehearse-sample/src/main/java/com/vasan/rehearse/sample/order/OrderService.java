package com.vasan.rehearse.sample.order;

import com.vasan.rehearse.agent.AgentAction;
import com.vasan.rehearse.agent.Risk;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    @AgentAction(risk = Risk.HIGH, entity = com.vasan.rehearse.sample.order.Order.class,
            idParam = "orderId", alsoSnapshot = { com.vasan.rehearse.sample.order.Wallet.class },
            compensation = "reverseRefund")
    public com.vasan.rehearse.sample.order.Refund refundOrder(long orderId, BigDecimal amount) {

        com.vasan.rehearse.sample.order.Order order = orders.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown order " + orderId));

        if (order.getStatus() != com.vasan.rehearse.sample.order.OrderStatus.PAID) {
            throw new IllegalStateException("Order " + orderId + " is not refundable");
        }

        order.setStatus(com.vasan.rehearse.sample.order.OrderStatus.REFUNDED);

        com.vasan.rehearse.sample.order.Wallet wallet = wallets.findById(1L)
                .orElseThrow(() -> new IllegalStateException("Demo wallet missing"));

        wallet.setBalance(wallet.getBalance().subtract(amount));

        return refunds.save(new Refund(orderId, amount, Instant.now()));
    }

    @Transactional
    public void reverseRefund(long orderId, BigDecimal amount) {
        Order order = orders.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown order " + orderId));

        if (order.getStatus() != com.vasan.rehearse.sample.order.OrderStatus.REFUNDED) {
            throw new IllegalStateException("Order " + orderId + " is not refunded");
        }

        order.setStatus(OrderStatus.PAID);

        Wallet wallet = wallets.findById(1L).orElseThrow();
        wallet.setBalance(wallet.getBalance().add(amount));
    }
}