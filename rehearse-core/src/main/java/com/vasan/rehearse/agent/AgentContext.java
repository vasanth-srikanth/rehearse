package com.vasan.rehearse.agent;

public final class AgentContext {

    private static final ThreadLocal<Ctx> HOLDER = new ThreadLocal<>();

    private AgentContext() {}

    public static void set(Ctx ctx) { HOLDER.set(ctx); }

    public static Ctx get() {
        Ctx ctx = HOLDER.get();
        if (ctx == null) throw new IllegalStateException("No agent context on this thread");
        return ctx;
    }

    public static boolean isSet() { return HOLDER.get() != null; }

    public static void clear() { HOLDER.remove(); }

    public static final class Ctx {
        private final String agentId;
        private final Mode mode;
        private final Plan plan;

        public Ctx(String agentId, Mode mode, Plan plan) {
            this.agentId = agentId;
            this.mode = mode;
            this.plan = plan;
        }

        public String agentId() { return agentId; }
        public Mode mode() { return mode; }
        public Plan plan() { return plan; }
    }
}