
package com.aiops.controller;

import com.aiops.service.DeepSeekService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/deepseek")
public class DeepSeekController {

    private final DeepSeekService deepSeekService;

    public DeepSeekController(DeepSeekService deepSeekService) {
        this.deepSeekService = deepSeekService;
    }

    @GetMapping("/test")
    public Map<String, Object> test(
            @RequestParam(defaultValue = "Redis连接超时应该怎么排查？")
            String question) {

        String answer = deepSeekService.chat(question);

        return Map.of(
                "question", question,
                "answer", answer
        );
    }
}
