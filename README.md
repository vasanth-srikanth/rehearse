# Rehearse

**Preview exactly what an AI agent's is going to change, approve the difference, apply it once, undo it later.**

Rehearse is a safety layer for agent-triggered writes. When an agent calls a method, Rehearse runs it for real inside a transaction, records what changed, rolls everything back, and shows a human the diff. Only after approval does the change commit, exactly once. Every apply and undo goes into a tamper-evident audit log.

![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5.16-6DB33F)
![License](https://img.shields.io/badge/license-MIT-blue)

---

## why
Agents can call your APIs now, and the usual safeguard is a popup: *"Agent wants to run refundOrder. Allow?"* That tells the reviewer nothing about what will actually change.

A refund sounds small, but it also debits a wallet, sends an email and moves the order to a terminal state. If the agent got the amount wrong, you find out afterwards and fix it by hand in the database.

Rehearse is meant to sit alongside approval gateways such as HumanLayer or Cordum. They decide whether an agent may act. Rehearse shows what the action does and makes it reversible.

## Try it
Open **http://localhost:8080** and click through the flow. Or drive it with curl:

## Use it in your code
One annotation on a service method:

```java
@Transactional
@AgentAction(risk = Risk.HIGH,
        entity = Order.class,
        idParam = "orderId",
        alsoSnapshot = { Wallet.class },   // other tables this action touches
        compensation = "reverseRefund")    // how to undo it
public Refund refundOrder(long orderId, BigDecimal amount) { ... }
```
In PLAN mode, an AOP aspect snapshots the rows, runs the method, diffs the result and rolls back. In APPLY mode, it re-checks the row version and commits.
An AOP aspect intercepts that method: in `PLAN` mode it snapshots, runs, diffs and rolls back; in `APPLY` mode it re-checks the row version and commits.

---