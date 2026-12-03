package com.vasan.rehearse.sample.demo;

import com.vasan.rehearse.agent.PlanStore;
import com.vasan.rehearse.audit.AuditLogRepository;
import com.vasan.rehearse.sample.order.Order;
import com.vasan.rehearse.sample.order.OrderRepository;
import com.vasan.rehearse.sample.order.OrderStatus;
import com.vasan.rehearse.sample.order.RefundRepository;
import com.vasan.rehearse.sample.order.Wallet;
import com.vasan.rehearse.sample.order.WalletRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class DemoResetService {

    private final OrderRepository orders;
    private final WalletRepository wallets;
    private final RefundRepository refunds;
    private final AuditLogRepository audit;
    private final PlanStore plans;

    public DemoResetService(OrderRepository orders, WalletRepository wallets,
                            RefundRepository refunds, AuditLogRepository audit, PlanStore plans) {
        this.orders = orders;
        this.wallets = wallets;
        this.refunds = refunds;
        this.audit = audit;
        this.plans = plans;
    }

    @Transactional
    public void reset() {
        Order order = orders.findById(1234L)
                .orElseThrow(() -> new IllegalStateException("Seed order missing"));
        order.setStatus(OrderStatus.PAID);

        Wallet wallet = wallets.findById(1L)
                .orElseThrow(() -> new IllegalStateException("Seed wallet missing"));
        wallet.setBalance(new BigDecimal("5000.00"));

        refunds.deleteAll();
        audit.deleteAll();
        plans.clear();
    }
}
