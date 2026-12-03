package com.vasan.rehearse.autoconfigure;

import com.vasan.rehearse.agent.*;
import com.vasan.rehearse.audit.AuditLogRepository;
import com.vasan.rehearse.audit.AuditService;
import com.vasan.rehearse.audit.UndoService;
import com.vasan.rehearse.autoconfigure.web.AuditController;
import com.vasan.rehearse.autoconfigure.web.PlanController;
import com.vasan.rehearse.autoconfigure.web.RehearseExceptionHandler;
import jakarta.persistence.EntityManager;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurationPackage;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.data.jpa.JpaRepositoriesAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigureBefore;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Wires the safety layer into any Spring Boot application.
 *
 * <p>{@code @AutoConfigurationPackage} appends {@code com.vasan.rehearse.audit}
 * to the packages Spring scans for entities and repositories, so the host app
 * keeps scanning its own — it is additive, not a replacement.
 */
@AutoConfiguration
@AutoConfigureBefore(JpaRepositoriesAutoConfiguration.class)
@AutoConfigurationPackage(basePackages = "com.vasan.rehearse.audit")
@ConditionalOnProperty(prefix = "rehearse", name = "enabled", havingValue = "true", matchIfMissing = true)
public class RehearseAutoConfiguration {

    @Bean
    public PlanStore planStore() {
        return new PlanStore();
    }

    @Bean
    public AgentRunner agentRunner(PlatformTransactionManager txManager) {
        return new AgentRunner(txManager);
    }

    @Bean
    public AgentActionAspect agentActionAspect(EntityManager em) {
        return new AgentActionAspect(em);
    }

    @Bean
    public AuditService auditService(AuditLogRepository repo) {
        return new AuditService(repo);
    }

    @Bean
    public UndoService undoService(AuditLogRepository repo, CompensationInvoker invoker, AuditService audit) {
        return new UndoService(repo, invoker, audit);
    }

    @Bean
    public PlanController planController(PlanStore store, AgentRunner runner,
                                         AuditService audit, PlanService plans) {
        return new PlanController(store, runner, audit, plans);
    }

    @Bean
    public AuditController auditController(AuditLogRepository repo, AuditService audit, UndoService undo) {
        return new AuditController(repo, audit, undo);
    }

    @Bean
    public RehearseExceptionHandler rehearseExceptionHandler() {
        return new RehearseExceptionHandler();
    }

    @Bean
    public ActionCatalog actionCatalog(ApplicationContext ctx) {
        return new ActionCatalog(ctx);
    }

    @Bean
    public PlanService planService(ActionCatalog catalog, AgentRunner runner, PlanStore store) {
        return new PlanService(catalog, runner, store);
    }
}
