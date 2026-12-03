package com.vasan.rehearse.sample;

import com.vasan.rehearse.sample.order.WalletRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class M1DomainTest {

    @Autowired
    com.vasan.rehearse.sample.order.OrderService orders;
    @Autowired
    com.vasan.rehearse.sample.order.OrderRepository orderRepo;
    @Autowired
    WalletRepository walletRepo;

    @Test
    void refundChangesStatusAndDebitsWallet() {
        orders.refundOrder(1234L, new BigDecimal("500.00"));

        assertThat(orderRepo.findById(1234L).orElseThrow().getStatus())
                .isEqualTo(com.vasan.rehearse.sample.order.OrderStatus.REFUNDED);
        assertThat(walletRepo.findById(1L).orElseThrow().getBalance())
                .isEqualByComparingTo("4500.00");
    }
}