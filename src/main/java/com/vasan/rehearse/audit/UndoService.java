package com.vasan.rehearse.audit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vasan.rehearse.agent.CompensationDispatcher;
import com.vasan.rehearse.agent.PlanStateException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UndoService {

    private final AuditLogRepository repo;
    private final CompensationDispatcher dispatcher;
    private final AuditService auditService;
    private final ObjectMapper mapper = new ObjectMapper();

    public UndoService(AuditLogRepository repo, CompensationDispatcher dispatcher, AuditService auditService) {
        this.repo = repo;
        this.dispatcher = dispatcher;
        this.auditService = auditService;
    }

    @Transactional
    public AuditLog undo(long auditId) {
        AuditLog original = repo.findById(auditId)
                .orElseThrow(() -> new AuditNotFoundException(auditId));

        if (!"APPLY".equals(original.getType()))
            throw new PlanStateException("Only APPLY entries can be undone");

        var already = repo.findByPlanIdAndType(original.getPlanId(), "UNDO");
        if (already.isPresent()) return already.get();          // idempotent

        JsonNode args;
        try {
            args = mapper.readTree(original.getPayloadJson()).get("args");
        } catch (Exception e) {
            throw new IllegalStateException("Corrupt audit payload", e);
        }

        dispatcher.invoke(original.getCompensation(), args);
        return auditService.recordUndo(original);
    }
}