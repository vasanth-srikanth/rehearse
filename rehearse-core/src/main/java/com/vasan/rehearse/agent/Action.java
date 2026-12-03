package com.vasan.rehearse.agent;

import java.lang.reflect.Method;
import java.util.List;

public record Action(String name, Risk risk, String entity, String idParam,
                     boolean reversible, String compensation,
                     List<String> params, Object bean, Method method) {

    public Object invoke(Object[] args) {
        return MethodInvoker.invoke(bean, method, args);
    }
}