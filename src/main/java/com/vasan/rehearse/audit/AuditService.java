package com.vasan.rehearse.audit;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vasan.rehearse.agent.Plan;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Map;

@Service
public class AuditService {

    private final AuditLogRepository repo;
    private final ObjectMapper mapper = new ObjectMapper();

    public AuditService(AuditLogRepository repo) {
        this.repo = repo;
    }

    public AuditLog recordApply(Plan plan, String approver) {
        return append(plan.getPlanId(), "APPLY", plan.getAgent(), approver,
                plan.getAction(), plan.getCompensation(), toJson(plan));
    }

    public AuditLog recordUndo(AuditLog original) {
        String payload = toJson(Map.of(
                "undoOf", original.getId(),
                "planId", original.getPlanId(),
                "action", original.getAction()));
        return append(original.getPlanId(), "UNDO", original.getAgentId(), original.getApprover(),
                original.getAction(), original.getCompensation(), payload);
    }

    // synchronized for v0: one chain at a time (see teaching note at the end)
    private synchronized AuditLog append(String planId, String type, String agentId, String approver,
                                         String action, String compensation, String payloadJson) {
        String prev = repo.findTopByOrderByIdDesc()
                .map(AuditLog::getHash)
                .orElse("GENESIS");

        String hash = sha256(prev + payloadJson);

        return repo.save(new AuditLog(planId, type, agentId, approver, action,
                compensation, payloadJson, prev, hash, Instant.now()));
    }

    /** Walk the chain and recompute every hash. */
    public boolean verifyChain() {
        String prev = "GENESIS";
        for (AuditLog row : repo.findAllByOrderByIdAsc()) {
            if (!row.getPrevHash().equals(prev)) return false;
            if (!row.getHash().equals(sha256(prev + row.getPayloadJson()))) return false;
            prev = row.getHash();
        }
        return true;
    }

    static String sha256(String input) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private String toJson(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}