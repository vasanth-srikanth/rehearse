package com.vasan.rehearse.audit;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
    Optional<AuditLog> findTopByOrderByIdDesc();
    Optional<AuditLog> findByPlanIdAndType(String planId, String type);
    List<AuditLog> findAllByOrderByIdAsc();
}