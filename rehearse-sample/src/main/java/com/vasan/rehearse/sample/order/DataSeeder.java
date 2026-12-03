package com.vasan.rehearse.sample.order;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class DataSeeder implements CommandLineRunner {

    private final OrderRepository orders;
    private final WalletRepository wallets;

    public DataSeeder(OrderRepository orders, WalletRepository wallets) {
        this.orders = orders;
        this.wallets = wallets;
    }

    @Override
    public void run(String... args) {
        if (orders.existsById(1234L)) return;   // why: idempotent — safe on every startup

        orders.save(new Order(1234L, "customer@example.com",
                new BigDecimal("500.00"), OrderStatus.PAID));

        wallets.save(new Wallet(1L, new BigDecimal("5000.00")));
    }
}