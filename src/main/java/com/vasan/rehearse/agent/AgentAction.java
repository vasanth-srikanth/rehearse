package com.vasan.rehearse.agent;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface AgentAction {
    Risk risk() default Risk.LOW;
    Class<?> entity();
    String idParam();
    /** Extra entity types this action mutates, included in the plan diff. */
    Class<?>[] alsoSnapshot() default {};
    String compensation() default "";
}
