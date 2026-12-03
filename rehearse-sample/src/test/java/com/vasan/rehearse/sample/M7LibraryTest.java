package com.vasan.rehearse.sample;

import com.vasan.rehearse.autoconfigure.web.CreatePlanRequest;
import com.vasan.rehearse.sample.order.WalletRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;

import com.fasterxml.jackson.databind.JsonNode;
import com.vasan.rehearse.agent.*;
import org.springframework.http.*;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class M7LibraryTest {

    @Autowired
    TestRestTemplate rest;
    @Autowired
    WalletRepository wallets;

    private HttpHeaders json() {
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.APPLICATION_JSON);
        h.set("X-Agent-Id", "claude-7");
        return h;
    }

    @Test
    void catalogListsAnnotatedActions() {
        var res = rest.getForEntity("/actions", JsonNode.class);

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode refund = null;
        for (JsonNode node : res.getBody()) {
            if ("refundOrder".equals(node.get("name").asText())) refund = node;
        }
        assertThat(refund).isNotNull();
        assertThat(refund.get("risk").asText()).isEqualTo("HIGH");
        assertThat(refund.get("reversible").asBoolean()).isTrue();
        assertThat(refund.get("params").toString()).contains("orderId").contains("amount");
    }

    @Test
    void genericEndpointProducesTheSameDiff() {
        var res = rest.exchange("/plans", HttpMethod.POST, new HttpEntity<>(
                        new CreatePlanRequest("refundOrder",
                                Map.of("orderId", 1234, "amount", new BigDecimal("500.00"))), json()),
                JsonNode.class);

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(res.getBody().get("changes").toString())
                .contains("Wallet").contains("balance");
        assertThat(wallets.findById(1L).orElseThrow().getBalance()).isEqualByComparingTo("5000.00");
    }

    @Test
    void unknownActionIsRejected() {
        var res = rest.exchange("/plans", HttpMethod.POST, new HttpEntity<>(
                new CreatePlanRequest("dropAllTables", Map.of()), json()), JsonNode.class);

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void missingArgumentIsRejected() {
        var res = rest.exchange("/plans", HttpMethod.POST, new HttpEntity<>(
                new CreatePlanRequest("refundOrder", Map.of("orderId", 1234)), json()), JsonNode.class);

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(res.getBody().get("message").asText()).contains("amount");
    }

    @Test
    void genericFlowAppliesAndUndoes() {
        var created = rest.exchange("/plans", HttpMethod.POST, new HttpEntity<>(
                        new CreatePlanRequest("refundOrder",
                                Map.of("orderId", 1234, "amount", new BigDecimal("500.00"))), json()),
                JsonNode.class);
        String planId = created.getBody().get("planId").asText();

        var approved = rest.exchange("/plans/" + planId + "/approve", HttpMethod.POST,
                new HttpEntity<>(new ApproveRequest("vasan"), json()), JsonNode.class);
        String token = approved.getBody().get("token").asText();

        var applied = rest.exchange("/plans/" + planId + "/apply", HttpMethod.POST,
                new HttpEntity<>(new ApplyRequest(token), json()), JsonNode.class);
        long auditId = applied.getBody().get("auditId").asLong();

        assertThat(wallets.findById(1L).orElseThrow().getBalance()).isEqualByComparingTo("4500.00");

        rest.postForEntity("/actions/" + auditId + "/undo", null, JsonNode.class);

        assertThat(wallets.findById(1L).orElseThrow().getBalance()).isEqualByComparingTo("5000.00");
        assertThat(rest.getForEntity("/audit/verify", JsonNode.class)
                .getBody().get("valid").asBoolean()).isTrue();
    }
}