package com.vasan.rehearse.agent;

import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;
import java.util.function.Supplier;

@Component
public class AgentRunner {

    private final TransactionTemplate requiresNew;

    public AgentRunner(PlatformTransactionManager txManager) {
        this.requiresNew = new TransactionTemplate(txManager);
        this.requiresNew.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public Plan run(String agentId, String action, Risk risk, Mode mode, Supplier<?> call) {
        String planId = "p_" + UUID.randomUUID().toString().substring(0, 8);
        Plan plan = new Plan(planId, action, agentId, risk);

        return requiresNew.execute(status -> {
            AgentContext.set(new AgentContext.Ctx(agentId, mode, plan));
            try {
                call.get();
                if (mode == Mode.PLAN) {
                    status.setRollbackOnly();
                }
                return plan;
            } finally {
                AgentContext.clear();
            }
        });
    }
}