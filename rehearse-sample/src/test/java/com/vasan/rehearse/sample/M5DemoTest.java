package com.vasan.rehearse.sample;

import com.fasterxml.jackson.databind.JsonNode;
import com.vasan.rehearse.agent.*;
import com.vasan.rehearse.sample.demo.RefundRequest;
import com.vasan.rehearse.audit.AuditLogRepository;
import com.vasan.rehearse.sample.order.WalletRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;
import org.springframework.test.annotation.DirtiesContext;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class M5DemoTest {

    @Autowired TestRestTemplate rest;
    @Autowired
    com.vasan.rehearse.sample.order.OrderRepository orders;
    @Autowired
    WalletRepository wallets;
    @Autowired AuditLogRepository auditRepo;

    private HttpHeaders json() {
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.APPLICATION_JSON);
        h.set("X-Agent-Id", "claude-7");
        return h;
    }

    @Test
    void resetRestoresSeedState() {
        var planned = rest.exchange("/agent/actions/refund", HttpMethod.POST,
                new HttpEntity<>(new RefundRequest(1234L, new BigDecimal("500.00")), json()),
                JsonNode.class);
        String planId = planned.getBody().get("planId").asText();

        var approved = rest.exchange("/plans/" + planId + "/approve", HttpMethod.POST,
                new HttpEntity<>(new ApproveRequest("vasan"), json()), JsonNode.class);
        String token = approved.getBody().get("token").asText();

        rest.exchange("/plans/" + planId + "/apply", HttpMethod.POST,
                new HttpEntity<>(new ApplyRequest(token), json()), JsonNode.class);

        assertThat(orders.findById(1234L).orElseThrow().getStatus()).isEqualTo(com.vasan.rehearse.sample.order.OrderStatus.REFUNDED);
        assertThat(auditRepo.count()).isEqualTo(1);

        rest.exchange("/demo/reset", HttpMethod.POST, HttpEntity.EMPTY, JsonNode.class);

        assertThat(orders.findById(1234L).orElseThrow().getStatus()).isEqualTo(com.vasan.rehearse.sample.order.OrderStatus.PAID);
        assertThat(wallets.findById(1L).orElseThrow().getBalance()).isEqualByComparingTo("5000.00");
        assertThat(auditRepo.count()).isZero();
    }

    @Test
    void homePageIsServed() {
        var res = rest.getForEntity("/", String.class);
        assertThat(res.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(res.getBody()).contains("Rehearse");
    }
}