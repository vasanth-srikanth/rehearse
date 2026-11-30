package com.vasan.rehearse.agent;

public record Change(String entity, Object id, String field, Object before, Object after) {
}
