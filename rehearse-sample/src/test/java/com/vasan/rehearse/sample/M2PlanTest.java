package com.vasan.rehearse.sample;

import com.vasan.rehearse.agent.Plan;
import com.vasan.rehearse.sample.demo.RefundRequest;
import com.vasan.rehearse.sample.order.WalletRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class M2PlanTest {

    @Autowired TestRestTemplate rest;
    @Autowired
    com.vasan.rehearse.sample.order.OrderRepository orderRepo;
    @Autowired
    WalletRepository walletRepo;

    @Test
    void planReturnsDiffAndCommitsNothing() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("X-Agent-Id", "claude-7");

        HttpEntity<RefundRequest> request =
                new HttpEntity<>(new RefundRequest(1234L, new BigDecimal("500.00")), headers);

        ResponseEntity<Plan> res =
                rest.exchange("/agent/actions/refund", HttpMethod.POST, request, Plan.class);

        assertThat(res.getStatusCode().value()).isEqualTo(202);
        assertThat(res.getBody()).isNotNull();
        assertThat(res.getBody().getChanges()).isNotEmpty();
        assertThat(res.getBody().getChanges())
                .anyMatch(c -> "Wallet".equals(c.entity()) && "balance".equals(c.field()));

        // the point of the whole exercise:
        assertThat(orderRepo.findById(1234L).orElseThrow().getStatus()).isEqualTo(com.vasan.rehearse.sample.order.OrderStatus.PAID);
        assertThat(walletRepo.findById(1L).orElseThrow().getBalance()).isEqualByComparingTo("5000.00");
    }
}