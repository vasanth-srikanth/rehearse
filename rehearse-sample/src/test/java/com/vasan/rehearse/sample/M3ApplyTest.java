package com.vasan.rehearse.sample;

import com.vasan.rehearse.agent.*;
import com.vasan.rehearse.sample.demo.RefundRequest;
import com.fasterxml.jackson.databind.JsonNode;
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
class M3ApplyTest {

    @Autowired TestRestTemplate rest;
    @Autowired
    WalletRepository wallets;
    @Autowired
    com.vasan.rehearse.sample.order.OrderRepository orders;

    private HttpHeaders json() {
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.APPLICATION_JSON);
        h.set("X-Agent-Id", "claude-7");
        return h;
    }

    private String plan() {
        var res = rest.exchange("/agent/actions/refund", HttpMethod.POST,
                new HttpEntity<>(new RefundRequest(1234L, new BigDecimal("500.00")), json()),
                JsonNode.class);
        assertThat(res.getStatusCode().value()).isEqualTo(202);
        return res.getBody().get("planId").asText();
    }

    private String approve(String planId) {
        var res = rest.exchange("/plans/" + planId + "/approve", HttpMethod.POST,
                new HttpEntity<>(new ApproveRequest("vasan"), json()), JsonNode.class);
        assertThat(res.getStatusCode().value()).isEqualTo(200);
        return res.getBody().get("token").asText();
    }

    private ResponseEntity<JsonNode> apply(String planId, String token) {
        return rest.exchange("/plans/" + planId + "/apply", HttpMethod.POST,
                new HttpEntity<>(new ApplyRequest(token), json()), JsonNode.class);
    }

    @Test
    void approveThenApplyRefundsOnce() {
        String id = plan();
        String token = approve(id);

        var res = apply(id, token);
        assertThat(res.getStatusCode().value()).isEqualTo(200);
        assertThat(res.getBody().get("status").asText()).isEqualTo("APPLIED");

        assertThat(orders.findById(1234L).orElseThrow().getStatus()).isEqualTo(com.vasan.rehearse.sample.order.OrderStatus.REFUNDED);
        assertThat(wallets.findById(1L).orElseThrow().getBalance()).isEqualByComparingTo("4500.00");
    }

    @Test
    void applyingTwiceDoesNotRefundTwice() {
        String id = plan();
        String token = approve(id);

        assertThat(apply(id, token).getStatusCode().value()).isEqualTo(200);
        assertThat(apply(id, token).getStatusCode().value()).isEqualTo(200);   // replay

        assertThat(wallets.findById(1L).orElseThrow().getBalance()).isEqualByComparingTo("4500.00");
    }

    @Test
    void stalePlanIsRejected() {
        String id = plan();
        String token = approve(id);

        // someone else edits the order while the human is deciding
        com.vasan.rehearse.sample.order.Order o = orders.findById(1234L).orElseThrow();
        o.setCustomerEmail("changed@example.com");
        orders.saveAndFlush(o);

        assertThat(apply(id, token).getStatusCode().value()).isEqualTo(409);
        assertThat(orders.findById(1234L).orElseThrow().getStatus()).isEqualTo(com.vasan.rehearse.sample.order.OrderStatus.PAID);
    }
}