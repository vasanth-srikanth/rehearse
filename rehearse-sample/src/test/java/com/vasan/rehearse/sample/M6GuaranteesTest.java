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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class M6GuaranteesTest {

    @Autowired TestRestTemplate rest;
    @Autowired
    com.vasan.rehearse.sample.order.OrderRepository orders;
    @Autowired
    WalletRepository wallets;
    @Autowired AuditLogRepository auditRepo;
    @Autowired JdbcTemplate jdbc;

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
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        return res.getBody().get("planId").asText();
    }

    private String approve(String planId) {
        var res = rest.exchange("/plans/" + planId + "/approve", HttpMethod.POST,
                new HttpEntity<>(new ApproveRequest("vasan"), json()), JsonNode.class);
        return res.getBody().get("token").asText();
    }

    private ResponseEntity<JsonNode> apply(String planId, String token) {
        return rest.exchange("/plans/" + planId + "/apply", HttpMethod.POST,
                new HttpEntity<>(new ApplyRequest(token), json()), JsonNode.class);
    }

    @Test
    void planModeCommitsNothing() {
        plan();

        assertThat(orders.findById(1234L).orElseThrow().getStatus()).isEqualTo(com.vasan.rehearse.sample.order.OrderStatus.PAID);
        assertThat(wallets.findById(1L).orElseThrow().getBalance()).isEqualByComparingTo("5000.00");
        assertThat(auditRepo.count()).isZero();
    }

    @Test
    void applyTwiceDebitsOnce() {
        String planId = plan();
        String token = approve(planId);

        var first = apply(planId, token);
        var second = apply(planId, token);

        assertThat(first.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(second.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(second.getBody().get("auditId").asLong())
                .isEqualTo(first.getBody().get("auditId").asLong());

        assertThat(auditRepo.count()).isEqualTo(1);
        assertThat(wallets.findById(1L).orElseThrow().getBalance()).isEqualByComparingTo("4500.00");
    }

    @Test
    void wrongTokenIsRejected() {
        String planId = plan();
        approve(planId);

        var res = apply(planId, "not-the-token");

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(orders.findById(1234L).orElseThrow().getStatus()).isEqualTo(com.vasan.rehearse.sample.order.OrderStatus.PAID);
        assertThat(wallets.findById(1L).orElseThrow().getBalance()).isEqualByComparingTo("5000.00");
        assertThat(auditRepo.count()).isZero();
    }

    @Test
    void stalePlanIsRejected() {
        String planId = plan();
        String token = approve(planId);

        // someone else touches the row the plan was built from
        com.vasan.rehearse.sample.order.Order order = orders.findById(1234L).orElseThrow();
        order.setStatus(com.vasan.rehearse.sample.order.OrderStatus.REFUNDED);
        orders.save(order);

        var res = apply(planId, token);

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(wallets.findById(1L).orElseThrow().getBalance()).isEqualByComparingTo("5000.00");
        assertThat(auditRepo.count()).isZero();
    }

    @Test
    void undoTwiceIsIdempotentAndChainVerifies() {
        String planId = plan();
        String token = approve(planId);
        long auditId = apply(planId, token).getBody().get("auditId").asLong();

        rest.postForEntity("/actions/" + auditId + "/undo", null, JsonNode.class);
        rest.postForEntity("/actions/" + auditId + "/undo", null, JsonNode.class);   // replay

        assertThat(wallets.findById(1L).orElseThrow().getBalance()).isEqualByComparingTo("5000.00");
        assertThat(auditRepo.count()).isEqualTo(2);

        var verify = rest.getForEntity("/audit/verify", JsonNode.class);
        assertThat(verify.getBody().get("valid").asBoolean()).isTrue();
    }

    @Test
    void tamperingBreaksTheChain() {
        String planId = plan();
        String token = approve(planId);
        long auditId = apply(planId, token).getBody().get("auditId").asLong();

        jdbc.update("update audit_log set payload_json = ? where id = ?",
                "{\"tampered\":true}", auditId);

        var verify = rest.getForEntity("/audit/verify", JsonNode.class);
        assertThat(verify.getBody().get("valid").asBoolean()).isFalse();
    }
}