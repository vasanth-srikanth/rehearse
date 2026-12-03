package com.vasan.rehearse.autoconfigure.web;

import com.vasan.rehearse.audit.AuditLog;
import com.vasan.rehearse.audit.AuditLogRepository;
import com.vasan.rehearse.audit.AuditService;
import com.vasan.rehearse.audit.UndoService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
public class AuditController {

    private final AuditLogRepository repo;
    private final AuditService auditService;
    private final UndoService undoService;

    public AuditController(AuditLogRepository repo, AuditService auditService, UndoService undoService) {
        this.repo = repo;
        this.auditService = auditService;
        this.undoService = undoService;
    }

    @GetMapping("/audit")
    public List<AuditLog> list() {
        return repo.findAllByOrderByIdAsc();
    }

    @GetMapping("/audit/verify")
    public Map<String, Object> verify() {
        return Map.of("valid", auditService.verifyChain(), "rows", repo.count());
    }

    @PostMapping("/actions/{auditId}/undo")
    public Map<String, Object> undo(@PathVariable long auditId) {
        AuditLog row = undoService.undo(auditId);
        return Map.of("status", "REVERSED", "undoAuditId", row.getId(), "planId", row.getPlanId());
    }
}
