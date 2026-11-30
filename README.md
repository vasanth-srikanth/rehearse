# Rehearse

Safety layer for AI agent writes: **plan → approve → apply → undo**.

An agent calls your endpoint. Instead of writing immediately, Rehearse runs the action in a
rollback-only transaction, returns a diff of what *would* change, waits for a human approval,
then commits once — and keeps a compensating action so it can be undone.

> Status: learning build. Milestones are tracked in [LEARNING.md](LEARNING.md).

## Stack

- Java 21
- Spring Boot 3.5.16 (Web, Data JPA, AOP, Validation)
- H2 in-memory database (Postgres later)
- Maven

## Run

```bash
mvn spring-boot:run
```

- App: http://localhost:8080
- H2 console: http://localhost:8080/h2-console
  - JDBC URL: `jdbc:h2:mem:rehearse`
  - User: `sa`, password: *(empty)*

## Test

```bash
mvn test
```

## Layout

```
src/main/java/com/vasan/rehearse/
├── RehearseApplication.java
├── order/        domain, repositories, business logic (you write this)
└── agent/        @AgentAction, aspect, runner, plan model (you write this)
```

## The demo flow (target state)

```bash
# 1. agent asks for a refund -> returns a PLAN, nothing committed
curl -X POST localhost:8080/agent/actions/refund \
  -H 'Content-Type: application/json' -H 'X-Agent-Id: claude-7' \
  -d '{"orderId":1234,"amount":500}'

# 2. human approves -> returns a one-time token
curl -X POST localhost:8080/plans/{planId}/approve \
  -H 'Content-Type: application/json' -d '{"approver":"vasan"}'

# 3. apply with the token -> commits once
curl -X POST localhost:8080/plans/{planId}/apply \
  -H 'Content-Type: application/json' -d '{"token":"..."}'

# 4. undo -> compensating action restores the previous state
curl -X POST localhost:8080/actions/{auditId}/undo
```
