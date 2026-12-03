package com.vasan.rehearse.sample.demo;

import com.vasan.rehearse.sample.order.Order;
import com.vasan.rehearse.sample.order.OrderRepository;
import com.vasan.rehearse.sample.order.Wallet;
import com.vasan.rehearse.sample.order.WalletRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/demo")
public class DemoController {

    private final DemoResetService reset;
    private final OrderRepository orders;
    private final WalletRepository wallets;

    public DemoController(DemoResetService reset, OrderRepository orders, WalletRepository wallets) {
        this.reset = reset;
        this.orders = orders;
        this.wallets = wallets;
    }

    @GetMapping("/state")
    public Map<String, Object> state() {
        Order o = orders.findById(1234L).orElseThrow();
        Wallet w = wallets.findById(1L).orElseThrow();

        return Map.of(
                "order", Map.of(
                        "id", o.getId(),
                        "status", o.getStatus().name(),
                        "amount", o.getAmount(),
                        "version", o.getVersion()),
                "wallet", Map.of(
                        "id", w.getId(),
                        "balance", w.getBalance()));
    }

    @PostMapping("/reset")
    public Map<String, Object> reset() {
        reset.reset();
        return Map.of("status", "RESET");
    }
}
