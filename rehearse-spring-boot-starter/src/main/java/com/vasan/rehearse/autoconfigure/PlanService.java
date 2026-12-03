package com.vasan.rehearse.autoconfigure;

import com.vasan.rehearse.agent.*;

import java.util.List;
import java.util.Map;

public class PlanService {

    private final ActionCatalog catalog;
    private final AgentRunner runner;
    private final PlanStore store;

    public PlanService(ActionCatalog catalog, AgentRunner runner, PlanStore store) {
        this.catalog = catalog;
        this.runner = runner;
        this.store = store;
    }

    public Plan plan(String actionName, Map<String, Object> args, String agentId) {
        Action action = catalog.action(actionName);
        Object[] bound = catalog.bind(action, args);

        var exec = runner.run(agentId, action.name(), action.risk(), Mode.PLAN,
                () -> action.invoke(bound));

        store.put(new PendingPlan(exec.plan(), () -> action.invoke(bound)));
        return exec.plan();
    }

    public PendingPlan find(String planId) {
        return store.get(planId);
    }

    public List<Map<String, Object>> describe() {
        return catalog.actions().stream()
                .map(a -> Map.<String, Object>of(
                        "name", a.name(),
                        "risk", a.risk().name(),
                        "entity", a.entity(),
                        "reversible", a.reversible(),
                        "params", a.params()))
                .toList();
    }
}