package com.aiops.config;

import com.aiops.service.trace.ToolCallingTraceHandler;
import io.micrometer.observation.ObservationRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

@Configuration
public class AiObservationConfig {

    @Bean
    @Primary
    public ObservationRegistry aiObservationRegistry(
            ToolCallingTraceHandler handler) {

        ObservationRegistry registry = ObservationRegistry.create();

        registry.observationConfig()
                .observationHandler(handler);

        System.out.println("[ToolTrace] ObservationRegistry 初始化完成");

        return registry;
    }
}