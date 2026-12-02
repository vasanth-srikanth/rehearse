# Rehearse

**See what your agent will do before it does it.**

A safety layer for AI-agent writes: **plan → approve → apply → undo**.

![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5.16-6DB33F)
![Tests](https://img.shields.io/badge/tests-16%20passing-brightgreen)
![License](https://img.shields.io/badge/license-MIT-blue)

---

## The problem

Agents can now call your APIs. The usual safeguard is an approval popup — *"Claude wants to run `refundOrder`. Allow?"* — which tells a human nothing about **what will actually change**.

Approving a refund *sounds* small. It also debits a wallet, sends an email, and flips an order to a terminal state. If the agent got the amount wrong, you find out afterwards, and the fix is a manual database edit.

Rehearse makes the agent's write **rehearsable**: the action is executed for real, the resulting changes are captured as a diff, the transaction is rolled back, and a human approves *that diff*. Apply commits it exactly once. Undo reverses it later through a registered compensating action.

This is complementary to approval gateways (HumanLayer, Cordum). Those decide *whether* an agent may act. Rehearse shows *what the action does* and makes it reversible.

---

## What it looks like

<!-- Record the 90-second demo and drop it here as docs/demo.gif -->
<!-- ![demo](docs/demo.gif) -->

```
Order  status   PAID   →  REFUNDED
Wallet balance  5000   →  4500        ← the change that actually matters
```

Then: **Approve** → **Apply** (once) → **Undo** → audit trail verifies.

---

## Try it

Requires Java 21 and Maven.

```bash
mvn spring-boot:run
```

Open **http://localhost:8080** and click through the flow. Or drive it with curl:

```bash
# 1. the agent asks for a refund — returns a PLAN, nothing committed
curl -X POST localhost:8080/agent/actions/refund \
  -H 'Content-Type: application/json' \
  -H 'X-Agent-Id: claude-agent-7' \
  -d '{"orderId":1234,"amount":500}'

# 2. a human approves — returns a one-time token (10 minute window)
curl -X POST localhost:8080/plans/{planId}/approve \
  -H 'Content-Type: application/json' \
  -d '{"approver":"vasan"}'

# 3. apply with the token — commits once, writes an APPLY audit row
curl -X POST localhost:8080/plans/{planId}/apply \
  -H 'Content-Type: application/json' \
  -d '{"token":"..."}'

# 4. undo — replays the registered compensating action, writes an UNDO row
curl -X POST localhost:8080/actions/{auditId}/undo
```

> Windows PowerShell: use `curl.exe` so the alias for `Invoke-WebRequest` doesn't eat your JSON.

Seeded state: order `#1234` (`PAID`, $500.00), wallet `#1` ($5,000.00). `POST /demo/reset` restores both.

---

## How it works

```mermaid
sequenceDiagram
    autonumber
    participant A as Agent
    participant R as Rehearse
    participant DB as Database
    participant H as Human

    A->>R: POST /agent/actions/refund
    R->>DB: BEGIN (REQUIRES_NEW)
    R->>DB: snapshot target row (+ declared related rows)
    R->>DB: run the real refundOrder()
    R->>DB: snapshot again → field-level diff
    R->>DB: ROLLBACK
    R-->>A: 202 plan{changes, baseVersion, compensation}

    H->>R: POST /plans/{id}/approve
    R-->>H: one-time token, expires in 10 min

    H->>R: POST /plans/{id}/apply {token}
    R->>R: token valid? plan approved? row still at baseVersion?
    R->>DB: BEGIN · refundOrder() · audit(APPLY) · COMMIT
    R-->>H: 200 auditId, result

    H->>R: POST /actions/{id}/undo
    R->>DB: reverseRefund() · audit(UNDO) · COMMIT
    R-->>H: 200
```

The trick is that the plan is produced by the **real code path**, not a parallel "dry run" implementation that can drift from it. `AgentRunner` wraps the call in a `REQUIRES_NEW` transaction and marks it rollback-only, so the business logic runs unmodified and nothing survives.

Wiring it into your own code is one annotation on a service method:

```java
@Transactional
@AgentAction(risk = Risk.HIGH,
        entity = Order.class,
        idParam = "orderId",
        alsoSnapshot = { Wallet.class },   // other tables this action touches
        compensation = "reverseRefund")    // how to undo it
public Refund refundOrder(long orderId, BigDecimal amount) { ... }
```

An AOP aspect intercepts that method: in `PLAN` mode it snapshots, runs, diffs and rolls back; in `APPLY` mode it re-checks the row version and commits.

---

## Guarantees

Each line is enforced by an integration test, not by convention.

| Guarantee | Test |
|---|---|
| Planning commits nothing — no status change, no wallet debit, no audit row | `M6GuaranteesTest.planModeCommitsNothing` |
| The plan shows **every** declared side effect, including the wallet | `M2PlanTest.planReturnsDiffAndCommitsNothing` |
| Applying twice debits once and returns the same `auditId` | `M6GuaranteesTest.applyTwiceDebitsOnce` |
| A wrong or missing token changes nothing | `M6GuaranteesTest.wrongTokenIsRejected` |
| A plan built on a stale row is rejected with `409` | `M6GuaranteesTest.stalePlanIsRejected` |
| Undo is idempotent and the chain still verifies | `M6GuaranteesTest.undoTwiceIsIdempotentAndChainVerifies` |
| Editing an audit row is detected | `M6GuaranteesTest.tamperingBreaksTheChain` |

```bash
mvn test        # 16 tests
```

---

## Design decisions

| Decision | Why not the obvious alternative |
|---|---|
| **Rollback-only `REQUIRES_NEW` transaction** for planning | A hand-written preview ("simulate what a refund would do") drifts from the real code. Running the actual method means the diff is always truthful. |
| **Compensating action** (`reverseRefund`) for undo | A database rollback only exists inside the transaction. Real undo happens minutes later and must also cover Stripe, email, queues — so it has to be a business action. |
| **One-time token + plan state machine** for apply | An `approved = true` flag lets a retry or a double-click apply twice. The state machine makes apply idempotent by construction. |
| **`@Version` captured at plan time** | Comparing timestamps is fuzzy; comparing the optimistic-lock version detects an edit to that exact row and fails closed with `409`. |
| **SHA-256 hash chain** for audit | A plain audit table can be edited by anyone with SQL access. Chaining `sha256(prevHash + payload)` makes silent edits detectable — `GET /audit/verify` recomputes the whole chain. |

---

## API

| Method | Path | Result |
|---|---|---|
| `POST` | `/agent/actions/refund` | `202` plan with diff, `baseVersion`, `compensation` |
| `POST` | `/plans/{planId}/approve` | `200` one-time token + expiry (`409` if already approved) |
| `POST` | `/plans/{planId}/apply` | `200` `auditId` (`401` bad token, `409` stale/applied-in-progress) |
| `POST` | `/actions/{auditId}/undo` | `200` compensating action applied, `UNDO` audit row written |
| `GET` | `/audit` | audit rows in chain order |
| `GET` | `/audit/verify` | `{"valid": true, "rows": n}` |
| `GET` | `/demo/state` | current order + wallet (used by the page) |
| `POST` | `/demo/reset` | restore seed state, clear plans and audit |

Agent identity travels in the `X-Agent-Id` header and is recorded on every audit row.

---

## Layout

```
src/main/java/com/vasan/rehearse/
├── RehearseApplication.java
├── agent/     @AgentAction, aspect, AgentRunner, plan model, state machine
├── order/     demo domain — Order, Wallet, Refund, OrderService
├── audit/     hash-chained audit log, undo, verification
└── demo/      seed/reset endpoints for the browser demo
src/main/resources/static/index.html    the one-page demo UI
src/test/java/.../milestones/           M1–M6 acceptance tests
LEARNING.md                             the build roadmap, milestone by milestone
```

---

## Limitations

Honest list — v0.1 is a single-node reference implementation.

- **Plans live in memory.** Restarting the app discards pending approvals. A real deployment needs a `plan` table with a TTL.
- **Single node only.** The audit append and plan store assume one JVM (`synchronized`). Two instances can fork the chain; the fix is a locked chain-head row or `SELECT … FOR UPDATE` inside the apply transaction.
- **Field-level diffs on declared entities.** Changes to child collections aren't captured, and any table the action touches must be named in `alsoSnapshot`.
- **Self-asserted approver.** `{"approver":"vasan"}` is not authentication — that belongs at the edge.
- **The agent is simulated.** Requests come from curl or the demo page; there is no MCP server or LLM planner yet.

---

## Roadmap

1. Split into `rehearse-core` / `rehearse-spring-boot-autoconfigure` / `rehearse-spring-boot-starter` so other projects can add it as a dependency.
2. An MCP tool adapter, so a real agent's tool call becomes a plan.
3. Postgres + Flyway, and a persistent plan store with TTL.
4. PII redaction in diffs (show `customer@•••.com`, keep the hash chain over the real payload).

---

## Stack

Java 21 · Spring Boot 3.5 (Web, Data JPA, AOP, Validation) · H2 in-memory · Maven · JUnit 5 + AssertJ + `TestRestTemplate`.

H2 console: http://localhost:8080/h2-console — JDBC URL `jdbc:h2:mem:rehearse`, user `sa`, empty password.

---

Built as a learning project, documented milestone by milestone in [LEARNING.md](LEARNING.md). MIT licensed.
