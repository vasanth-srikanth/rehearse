package com.vasan.rehearse.milestones;

import com.vasan.rehearse.order.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class M1DomainTest {

    @Autowired OrderService orders;
    @Autowired OrderRepository orderRepo;
    @Autowired WalletRepository walletRepo;

    @Test
    void refundChangesStatusAndDebitsWallet() {
        orders.refundOrder(1234L, new BigDecimal("500.00"));

        assertThat(orderRepo.findById(1234L).orElseThrow().getStatus())
                .isEqualTo(OrderStatus.REFUNDED);
        assertThat(walletRepo.findById(1L).orElseThrow().getBalance())
                .isEqualByComparingTo("4500.00");
    }
}