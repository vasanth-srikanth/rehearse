package com.vasan.rehearse.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;

public final class ArgBinder {

    private ArgBinder() {}

    public static Object[] bind(Method method, JsonNode args, ObjectMapper mapper) {
        Parameter[] params = method.getParameters();
        Object[] out = new Object[params.length];

        for (int i = 0; i < params.length; i++) {
            String name = params[i].getName();
            JsonNode node = args == null ? null : args.get(name);

            if (node == null || node.isNull()) {
                throw new IllegalArgumentException(
                        "Missing argument '" + name + "' for " + method.getName());
            }
            try {
                out[i] = mapper.convertValue(node, params[i].getType());
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Argument '" + name + "' for "
                        + method.getName() + " must be " + params[i].getType().getSimpleName(), e);
            }
        }
        return out;
    }
}