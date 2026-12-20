package com.aiops.service.trace;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationHandler;
import org.springframework.ai.tool.observation.ToolCallingObservationContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class ToolCallingTraceHandler
        implements ObservationHandler<ToolCallingObservationContext> {

    private static final Logger log =
            LoggerFactory.getLogger(ToolCallingTraceHandler.class);

    @Override
    public boolean supportsContext(Observation.Context context) {
        boolean supported =
                context instanceof ToolCallingObservationContext;

        if (supported) {
            log.info("[ToolTrace] 匹配到工具调用 Observation");
        }

        return supported;
    }

    @Override
    public void onStart(ToolCallingObservationContext context) {
        log.info(
                "[ToolTrace] onStart，工具名称：{}，线程：{}",
                context.getToolDefinition().name(),
                Thread.currentThread().getName()
        );

        ToolExecutionTraceCollector.onStart(context);
    }

    @Override
    public void onError(ToolCallingObservationContext context) {
        log.error(
                "[ToolTrace] onError，工具名称：{}，异常：{}",
                context.getToolDefinition().name(),
                context.getError()
        );

        ToolExecutionTraceCollector.onError(context);
    }

    @Override
    public void onStop(ToolCallingObservationContext context) {
        log.info(
                "[ToolTrace] onStop，工具名称：{}，结果：{}",
                context.getToolDefinition().name(),
                context.getToolCallResult()
        );

        ToolExecutionTraceCollector.onStop(context);
    }
}