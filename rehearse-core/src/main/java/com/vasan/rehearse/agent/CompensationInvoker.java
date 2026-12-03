package com.vasan.rehearse.agent;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * Executes the compensating action registered for a plan.
 *
 * <p>The core knows nothing about the application's domain. Whoever owns the
 * business logic supplies the implementation — in the sample app that is
 * {@code OrderCompensationInvoker}.
 */
public interface CompensationInvoker {

    void invoke(String compensation, JsonNode args);
}
