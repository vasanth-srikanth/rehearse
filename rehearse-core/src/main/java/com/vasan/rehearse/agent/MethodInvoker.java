package com.vasan.rehearse.agent;

import org.springframework.util.ReflectionUtils;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

final class MethodInvoker {

    private MethodInvoker() {}

    static Object invoke(Object bean, Method method, Object[] args) {
        try {
            ReflectionUtils.makeAccessible(method);
            return method.invoke(bean, args);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException re) throw re;
            if (cause instanceof Error err) throw err;
            throw new IllegalStateException(cause);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot invoke " + method.getName(), e);
        }
    }
}