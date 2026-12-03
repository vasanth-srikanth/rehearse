package com.vasan.rehearse.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.BeanCreationException;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.context.ApplicationContext;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.util.ReflectionUtils;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ActionCatalog implements CompensationInvoker, SmartInitializingSingleton {

    private record Compensating(Object bean, Method method) {}

    private final ApplicationContext ctx;
    private final ObjectMapper mapper = new ObjectMapper();
    private final Map<String, Action> actions = new LinkedHashMap<>();
    private final Map<String, Compensating> compensations = new LinkedHashMap<>();

    public ActionCatalog(ApplicationContext ctx) {
        this.ctx = ctx;
    }

    @Override
    public void afterSingletonsInstantiated() {
        for (String beanName : ctx.getBeanDefinitionNames()) {
            Class<?> type = ctx.getType(beanName);
            if (type == null || beanName.startsWith("org.springframework")) continue;

            Object bean;
            try {
                bean = ctx.getBean(beanName);
            } catch (BeanCreationException e) {
                continue;                                  // factory beans etc.
            }
            if (AopUtils.isAopProxy(bean) || type.getName().startsWith("com.vasan.rehearse.autoconfigure")) {
                // proxies are fine; the guard above only skips our own infrastructure
            }

            Class<?> target = AopUtils.getTargetClass(bean);
            for (Method method : ReflectionUtils.getAllDeclaredMethods(target)) {
                AgentAction action = AnnotatedElementUtils.findMergedAnnotation(method, AgentAction.class);
                if (action != null) register(bean, method, action);

                Compensates comp = AnnotatedElementUtils.findMergedAnnotation(method, Compensates.class);
                if (comp != null) register(bean, method, comp);
            }
        }
    }

    private void register(Object bean, Method method, AgentAction a) {
        String name = a.name().isBlank() ? method.getName() : a.name();
        if (actions.containsKey(name)) {
            throw new IllegalStateException("Duplicate @AgentAction '" + name + "' on "
                    + AopUtils.getTargetClass(bean).getName() + "." + method.getName());
        }
        List<String> params = Arrays.stream(method.getParameters()).map(Parameter::getName).toList();

        actions.put(name, new Action(name, a.risk(), a.entity().getSimpleName(), a.idParam(),
                !a.compensation().isBlank(), a.compensation(), params,
                bean, AopUtils.selectInvocableMethod(method, bean.getClass())));
    }

    private void register(Object bean, Method method, Compensates c) {
        if (compensations.putIfAbsent(c.value(),
                new Compensating(bean, AopUtils.selectInvocableMethod(method, bean.getClass()))) != null) {
            throw new IllegalStateException("Duplicate @Compensates '" + c.value() + "' on "
                    + AopUtils.getTargetClass(bean).getName() + "." + method.getName());
        }
    }

    public Action action(String name) {
        Action a = actions.get(name);
        if (a == null) throw new UnknownActionException(name);
        return a;
    }

    public List<Action> actions() {
        return List.copyOf(actions.values());
    }

    public Object[] bind(Action action, Map<String, Object> args) {
        return ArgBinder.bind(action.method(), mapper.valueToTree(args == null ? Map.of() : args), mapper);
    }

    @Override
    public void invoke(String compensation, JsonNode args) {
        Compensating ref = compensations.get(compensation);
        if (ref == null) {
            throw new PlanStateException("No compensation registered: '" + compensation + "'");
        }
        MethodInvoker.invoke(ref.bean(), ref.method(), ArgBinder.bind(ref.method(), args, mapper));
    }
}