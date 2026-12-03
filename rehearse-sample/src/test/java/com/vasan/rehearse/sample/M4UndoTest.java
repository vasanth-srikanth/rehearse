package com.vasan.rehearse.sample;

import com.fasterxml.jackson.databind.JsonNode;
import com.vasan.rehearse.agent.ApplyRequest;
import com.vasan.rehearse.agent.ApproveRequest;
import com.vasan.rehearse.agent.PlanStore;
import com.vasan.rehearse.sample.demo.RefundRequest;
import com.vasan.rehearse.audit.AuditLogRepository;
import com.vasan.rehearse.audit.AuditService;
import com.vasan.rehearse.sample.order.OrderRepository;
import com.vasan.rehearse.sample.order.OrderStatus;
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
class M4UndoTest {

    @Autowired
    TestRestTemplate rest;
    @Autowired
    OrderRepository orders;
    @Autowired
    WalletRepository wallets;
    @Autowired
    AuditLogRepository auditRepo;
    @Autowired
    AuditService auditService;
    @Autowired
    PlanStore planStore;

    @Test
    void applyThenUndoRestoresStateAndChainsAudit() {
        String id = plan();
        String token = approve(id);

        var applied = apply(id, token);
        assertThat(applied.getStatusCode().value()).isEqualTo(200);
        long auditId = applied.getBody().get("auditId").asLong();

        assertThat(orders.findById(1234L).orElseThrow().getStatus()).isEqualTo(OrderStatus.REFUNDED);

        var undone = rest.postForEntity("/actions/" + auditId + "/undo", null, JsonNode.class);
        assertThat(undone.getStatusCode().value()).isEqualTo(200);

        assertThat(orders.findById(1234L).orElseThrow().getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(wallets.findById(1L).orElseThrow().getBalance()).isEqualByComparingTo("5000.00");

        assertThat(auditRepo.count()).isEqualTo(2);
        assertThat(auditService.verifyChain()).isTrue();
    }

    @Test
    void undoTwiceIsIdempotent() {
        String id = plan();
        long auditId = apply(id, approve(id)).getBody().get("auditId").asLong();

        rest.postForEntity("/actions/" + auditId + "/undo", null, JsonNode.class);
        rest.postForEntity("/actions/" + auditId + "/undo", null, JsonNode.class);

        assertThat(auditRepo.count()).isEqualTo(2);   // no third row
        assertThat(wallets.findById(1L).orElseThrow().getBalance()).isEqualByComparingTo("5000.00");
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

    private HttpHeaders json() {
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.APPLICATION_JSON);
        h.set("X-Agent-Id", "claude-7");
        return h;
    }
}