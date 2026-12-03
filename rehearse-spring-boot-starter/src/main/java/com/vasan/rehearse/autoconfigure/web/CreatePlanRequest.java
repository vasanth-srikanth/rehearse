package com.vasan.rehearse.autoconfigure.web;

import java.util.Map;

public record CreatePlanRequest(String action, Map<String, Object> args) {}