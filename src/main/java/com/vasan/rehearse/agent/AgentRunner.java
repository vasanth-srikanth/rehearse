package com.vasan.rehearse.agent;

import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;
import java.util.function.Supplier;

@Component
public class AgentRunner {

    public record Execution<T>(Plan plan, T result) {}

    private final TransactionTemplate requiresNew;

    public AgentRunner(PlatformTransactionManager txManager) {
        this.requiresNew = new TransactionTemplate(txManager);
        this.requiresNew.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public <T> Execution<T> run(String agentId, String action, Risk risk, Mode mode, Supplier<T> call) {
        Plan plan = new Plan("p_" + UUID.randomUUID().toString().substring(0, 8), action, agentId, risk);
        return run(plan, mode, call);
    }

    public <T> Execution<T> run(Plan plan, Mode mode, Supplier<T> call) {
        return requiresNew.execute(status -> {
            AgentContext.set(new AgentContext.Ctx(plan.getAgent(), mode, plan));
            try {
                T result = call.get();
                if (mode == Mode.PLAN) status.setRollbackOnly();
                return new Execution<>(plan, result);
            } finally {
                AgentContext.clear();
            }
        });
    }
}