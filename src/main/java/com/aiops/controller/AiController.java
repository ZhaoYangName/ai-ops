package com.aiops.controller;

import com.aiops.service.AiService;
import com.aiops.service.SessionChatService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;

@RestController
@RequestMapping("/ai")
public class AiController {

    private final AiService aiService;
    private final SessionChatService sessionChatService;

    public AiController(
            AiService aiService,
            SessionChatService sessionChatService) {
        this.aiService = aiService;
        this.sessionChatService = sessionChatService;
    }

    @GetMapping("/ask")
    public Map<String, Object> ask(
            @RequestParam(required = false) String knowledgeId,
            @RequestParam String question,
            @RequestParam String conversationId) {

        return aiService.ask(knowledgeId, question, conversationId);
    }

    @GetMapping("/ask/report")
    public Map<String, Object> askForReport(
            @RequestParam(required = false) String knowledgeId,
            @RequestParam String question,
            @RequestParam String conversationId) {

        return aiService.askForReport(
                knowledgeId, question, conversationId);
    }

    @PostMapping(
            value = "/ask/image",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public Map<String, Object> askWithImage(
            @RequestParam("file") MultipartFile file,
            @RequestParam("question") String question,
            @RequestParam(required = false) String knowledgeId,
            @RequestParam String conversationId
    ) throws IOException {

        return aiService.askWithImage(
                knowledgeId, question, conversationId, file);
    }

    @PostMapping(
            value = "/ask/image/report",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public Map<String, Object> askWithImageForReport(
            @RequestParam(required = false) String knowledgeId,
            @RequestParam String question,
            @RequestParam String conversationId,
            @RequestPart("file") MultipartFile file) throws IOException {

        return aiService.askWithImageForReport(
                knowledgeId, question, conversationId, file);
    }
}