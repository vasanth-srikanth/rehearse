package com.vasan.rehearse.autoconfigure;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vasan.rehearse.agent.AgentAction;
import com.vasan.rehearse.agent.AgentContext;
import com.vasan.rehearse.agent.Change;
import com.vasan.rehearse.agent.Mode;
import com.vasan.rehearse.agent.StalePlanException;
import jakarta.persistence.EntityManager;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Aspect
public class AgentActionAspect {

    private final EntityManager em;
    private final ObjectMapper mapper = new ObjectMapper();

    public AgentActionAspect(EntityManager em) {
        this.em = em;
    }

    @Around("@annotation(action)")
    public Object around(ProceedingJoinPoint pjp, AgentAction action) throws Throwable {

        if (!AgentContext.isSet()) {
            return pjp.proceed();                 // normal call, not from an agent
        }

        AgentContext.Ctx ctx = AgentContext.get();
        if (ctx.mode() == Mode.APPLY) {
            assertNotStale(action, pjp);
            return pjp.proceed();
        }

        Object id = arg(pjp, action.idParam());

        JsonNode before = snapshot(action.entity(), id);   // MUST be before proceed()
        Map<String, JsonNode> relatedBefore = snapshotAll(action.alsoSnapshot());

        Object result = pjp.proceed();                     // runs your real method

        JsonNode after = snapshot(action.entity(), id);    // same entity, now mutated
        Map<String, JsonNode> relatedAfter = snapshotAll(action.alsoSnapshot());

        List<Change> changes = new ArrayList<>(diff(action.entity().getSimpleName(), id, before, after));
        changes.addAll(diffAll(relatedBefore, relatedAfter));

        ctx.plan().setChanges(changes);
        ctx.plan().setArgs(argumentMap(pjp));

        JsonNode v = before.get("version");
        if (v != null && !v.isNull()) {
            ctx.plan().setBaseVersion(v.asLong());
        }
        ctx.plan().setReversible(!action.compensation().isBlank());
        ctx.plan().setCompensation(action.compensation());
        return result;
    }

    private Object arg(ProceedingJoinPoint pjp, String name) {
        MethodSignature sig = (MethodSignature) pjp.getSignature();
        String[] names = sig.getParameterNames();          // works because Boot compiles with -parameters
        for (int i = 0; i < names.length; i++) {
            if (names[i].equals(name)) return pjp.getArgs()[i];
        }
        throw new IllegalStateException("Argument not found: " + name);
    }

    private JsonNode snapshot(Class<?> type, Object id) {
        Object entity = em.find(type, id);
        if (entity == null) return mapper.nullNode();
        return mapper.valueToTree(entity);                 // why: em.find returns the SAME managed
    }                                                      //      instance, so we copy it to JSON now

    private List<Change> diff(String entityName, Object id, JsonNode before, JsonNode after) {
        List<Change> out = new ArrayList<>();
        if (before == null || before.isNull() || after == null || after.isNull()) return out;

        before.fieldNames().forEachRemaining(field -> {
            if (field.equals("id") || field.equals("version")) return;   // noisy, not interesting
            JsonNode b = before.get(field);
            JsonNode a = after.get(field);
            if (!Objects.equals(b, a)) {
                out.add(new Change(entityName, id, field, text(b), text(a)));
            }
        });
        return out;
    }

    /** Snapshot every row of each declared type, keyed by "Type#id". Demo-grade. */
    private Map<String, JsonNode> snapshotAll(Class<?>[] types) {
        Map<String, JsonNode> out = new LinkedHashMap<>();
        var util = em.getEntityManagerFactory().getPersistenceUnitUtil();

        for (Class<?> type : types) {
            List<?> rows = em.createQuery("select e from " + type.getSimpleName() + " e", type)
                    .getResultList();
            for (Object row : rows) {
                Object entityId = util.getIdentifier(row);
                out.put(type.getSimpleName() + "#" + entityId, mapper.valueToTree(row));
            }
        }
        return out;
    }

    private List<Change> diffAll(Map<String, JsonNode> before, Map<String, JsonNode> after) {
        List<Change> out = new ArrayList<>();
        for (var entry : before.entrySet()) {
            JsonNode current = after.get(entry.getKey());
            if (current == null) continue;

            int sep = entry.getKey().indexOf('#');
            String type = entry.getKey().substring(0, sep);
            String entityId = entry.getKey().substring(sep + 1);

            out.addAll(diff(type, entityId, entry.getValue(), current));
        }
        return out;
    }

    private Object text(JsonNode node) {
        if (node == null || node.isNull()) return null;
        return node.isNumber() ? node.decimalValue() : node.asText();
    }

    private void assertNotStale(AgentAction action, ProceedingJoinPoint pjp) {
        Long base = AgentContext.get().plan().getBaseVersion();
        if (base == null) return;

        Object id = arg(pjp, action.idParam());
        JsonNode current = snapshot(action.entity(), id);

        if (current == null || current.isNull())
            throw new StalePlanException("Entity no longer exists");

        long now = current.get("version").asLong();
        if (now != base)
            throw new StalePlanException("Plan is stale: expected version " + base + ", found " + now);
    }

    private Map<String, Object> argumentMap(ProceedingJoinPoint pjp) {
        MethodSignature sig = (MethodSignature) pjp.getSignature();
        String[] names = sig.getParameterNames();
        Object[] values = pjp.getArgs();
        Map<String, Object> out = new LinkedHashMap<>();
        for (int i = 0; i < names.length; i++) out.put(names[i], values[i]);
        return out;
    }
}
