
package com.aiops.service.trace;

import org.springframework.ai.tool.observation.ToolCallingObservationContext;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ToolExecutionTraceCollector {

    private static final ThreadLocal<TraceSession> CURRENT =
            new ThreadLocal<>();

    private ToolExecutionTraceCollector() {
    }

    public static TraceSession open() {
        TraceSession session = new TraceSession(CURRENT.get());
        CURRENT.set(session);
        return session;
    }

    public static void onStart(ToolCallingObservationContext context) {
        TraceSession session = CURRENT.get();

        if (session == null) {
            return;
        }

        Map<String, Object> item = new LinkedHashMap<>();

        item.put("toolName", context.getToolDefinition().name());
        item.put("toolCallId", context.getToolCallId());
        item.put("arguments", context.getToolCallArguments());
        item.put("status", "RUNNING");

        session.executions.add(item);
        session.records.put(context, item);
        session.startTimes.put(context, System.nanoTime());
    }

    public static void onError(ToolCallingObservationContext context) {
        TraceSession session = CURRENT.get();

        if (session == null) {
            return;
        }

        Map<String, Object> item = session.records.get(context);

        if (item != null) {
            item.put("status", "FAILED");

            Throwable error = context.getError();

            if (error != null) {
                item.put("errorMessage", error.getMessage());
            }
        }
    }

    public static void onStop(ToolCallingObservationContext context) {
        TraceSession session = CURRENT.get();

        if (session == null) {
            return;
        }

        Map<String, Object> item = session.records.get(context);

        if (item == null) {
            return;
        }

        Long startTime = session.startTimes.get(context);

        if (startTime != null) {
            long duration =
                    (System.nanoTime() - startTime) / 1_000_000;

            item.put("durationMs", duration);
        }

        Throwable error = context.getError();

        if (error != null) {
            item.put("status", "FAILED");
        } else {
            item.put("status", "SUCCESS");
        }

        item.put("toolResult",
                truncate(context.getToolCallResult(), 3000));

        session.records.remove(context);
        session.startTimes.remove(context);
    }

    private static String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }

        if (value.length() <= maxLength) {
            return value;
        }

        return value.substring(0, maxLength) + "...(已截断)";
    }

    public static class TraceSession implements AutoCloseable {

        private final TraceSession previous;

        private final List<Map<String, Object>> executions =
                new ArrayList<>();

        private final Map<ToolCallingObservationContext,
                Map<String, Object>> records = new IdentityHashMap<>();

        private final Map<ToolCallingObservationContext,
                Long> startTimes = new IdentityHashMap<>();

        private TraceSession(TraceSession previous) {
            this.previous = previous;
        }

        public List<Map<String, Object>> getExecutions() {
            return new ArrayList<>(executions);
        }

        @Override
        public void close() {
            if (previous == null) {
                CURRENT.remove();
            } else {
                CURRENT.set(previous);
            }
        }
    }
}
