package com.santsa.mediaassistant.service;

import java.util.Map;

import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;

import com.santsa.mediaassistant.config.ClientResolver;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;

@Service
@Slf4j
@RequiredArgsConstructor
public class AssistantServiceImpl implements AssistantService {

    private final ClientResolver clientResolver;

    @Value("classpath:prompts/assistant/explain-condition.st")
    private Resource explainConditionPrompt;

    @Value("classpath:prompts/assistant/symptoms-analysis.st")
    private Resource symptomsAnalysisPrompt;

    @Value("classpath:prompts/assistant/diagnosis-cot.st")
    private Resource diagnosisWithReasoningPrompt;

    @Value("classpath:prompts/assistant/consult.st")
    private Resource consultPrompt;

    private PromptTemplate explainConditionTemplate;

    private PromptTemplate symptomsAnalysisTemplate;

    private PromptTemplate diagnosisWithReasoningTemplate;

    private PromptTemplate consultTemplate;

    private final ChatMemory chatMemory;

    private MessageChatMemoryAdvisor memoryAdvisor;

    @PostConstruct
    void init() {
        memoryAdvisor = MessageChatMemoryAdvisor.builder(chatMemory).build();
        explainConditionTemplate = new PromptTemplate(explainConditionPrompt);
        symptomsAnalysisTemplate = new PromptTemplate(symptomsAnalysisPrompt);
        diagnosisWithReasoningTemplate = new PromptTemplate(diagnosisWithReasoningPrompt);
        consultTemplate = new PromptTemplate(consultPrompt);
    }

    @Override
    public String chat(String prompt, String model, Long userId, String role) {
        log.info("Chat with model: {} and prompt: {} with user: {} and role: {}", model, prompt, userId, role);

        return clientResolver.resolve(model)
                .prompt(prompt)
                .toolContext(Map.of("userId", userId, "role", role))
                .advisors(a -> a.advisors(memoryAdvisor)
                        .param(ChatMemory.CONVERSATION_ID, String.valueOf(userId)))
                .call()
                .content();
    }

    @Override
    public Flux<String> chatStream(String prompt, String model, Long userId, String role) {
        log.info("Chat stream with model: {} and prompt: {} with user: {} and role: {}", model, prompt, userId, role);

        return clientResolver.resolve(model)
                .prompt(prompt)
                .toolContext(Map.of("userId", userId, "role", role))
                .advisors(a -> a.advisors(memoryAdvisor)
                        .param(ChatMemory.CONVERSATION_ID, String.valueOf(userId)))
                .stream()
                .content();
    }

    @Override
    public String explainCondtion(String condition, String model, Long userId) {
        log.info("Explaining condition: {} using model: {}", condition, model);

        String message = explainConditionTemplate.render(Map.of("condition", condition));

        return clientResolver.resolve(model)
                .prompt(message)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, String.valueOf(userId)))
                .call()
                .content();
    }

    @Override
    public String analyzeSymptoms(String symptoms, String model, Long userId) {
        log.info("Analyzing symptoms: {} using model: {}", symptoms, model);

        String message = symptomsAnalysisTemplate.render(Map.of("symptoms", symptoms));

        return clientResolver.resolve(model)
                .prompt(message)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, String.valueOf(userId)))
                .call()
                .content();
    }

    @Override
    public String diagnoseWithReasoning(String symptoms, String model, Long userId) {
        log.info("Diagnosing with reasoning for symptoms: {} using model: {}", symptoms, model);

        String message = diagnosisWithReasoningTemplate.render(Map.of("symptoms", symptoms));

        return clientResolver.resolve(model)
                .prompt(message)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, String.valueOf(userId)))
                .call()
                .content();
    }

    @Override
    public String consult(String query, String model, Long userId) {
        log.info("Consulting for query: {} using model: {}", query, model);

        String message = consultTemplate.render(Map.of("query", query));

        return clientResolver.resolve(model)
                .prompt(message)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, String.valueOf(userId)))
                .call()
                .content();
    }

}
