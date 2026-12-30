package com.santsa.mediaassistant.mcp;

import java.util.List;
import java.util.Map;

import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.mcp.annotation.McpArg;
import org.springframework.ai.mcp.annotation.McpPrompt;
import org.springframework.ai.mcp.annotation.McpResource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import io.modelcontextprotocol.spec.McpSchema;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Component
@Slf4j
@RequiredArgsConstructor
public class SymptomConsultationPrompProvider {

    @Value("classpath:prompts/mcp/symptom-consultation.st")
    private Resource symptomConsultationResource;

    private PromptTemplate symptomConsultationTemplate;

    @PostConstruct
    void init() {
        symptomConsultationTemplate = new PromptTemplate(symptomConsultationResource);
    }

    @McpPrompt(name = "symptom-consultation", description = "Build a structured message to consult about medical symptoms")
    public McpSchema.GetPromptResult symptomConsultation(
            @McpArg(name = "symptom", description = "Main patient symptom", required = true) String symptom) {
        String message = symptomConsultationTemplate.render(Map.of("symptom", symptom));

        return new McpSchema.GetPromptResult(
                "Inquiry regarding symptoms",
                List.of(new McpSchema.PromptMessage(McpSchema.Role.USER,
                        new McpSchema.TextContent(null, message, Map.of()))),
                Map.of());
    }

}
