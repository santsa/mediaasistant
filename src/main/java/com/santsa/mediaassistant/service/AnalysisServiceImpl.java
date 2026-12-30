package com.santsa.mediaassistant.service;

import java.util.List;
import java.util.Map;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import com.santsa.mediaassistant.config.ClientResolver;
import com.santsa.mediaassistant.dto.analysis.ConditionSummary;
import com.santsa.mediaassistant.dto.analysis.QueryClassification;
import com.santsa.mediaassistant.dto.analysis.SymptomAnalysis;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
public class AnalysisServiceImpl implements AnalysisService {

    private final ClientResolver clientResolver;

    @Value("classpath:prompts/analysis/structured-analysis.st")
    private Resource structuredAnalysisPrompt;

    @Value("classpath:prompts/analysis/condition-summary.st")
    private Resource conditionSummaryPrompt;

    @Value("classpath:prompts/analysis/related-conditions.st")
    private Resource relatedConditionsPrompt;

    @Value("classpath:prompts/analysis/query-classification.st")
    private Resource queryClassificationPrompt;

    private PromptTemplate structuredAnalysisTemplate;
    private PromptTemplate conditionSummaryTemplate;
    private PromptTemplate relatedConditionsTemplate;
    private PromptTemplate queryClassificationTemplate;

    @PostConstruct
    void init() {
        structuredAnalysisTemplate = new PromptTemplate(structuredAnalysisPrompt);
        conditionSummaryTemplate = new PromptTemplate(conditionSummaryPrompt);
        relatedConditionsTemplate = new PromptTemplate(relatedConditionsPrompt);
        queryClassificationTemplate = new PromptTemplate(queryClassificationPrompt);
    }

    @Override
    public ConditionSummary summarizeCondition(String condition, String model, Long userId) {

        log.info("Summarizing condition: {} using model: {}", condition, model);

        return clientResolver.resolve(model)
                .prompt()
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, String.valueOf(userId)))
                .user(conditionSummaryTemplate.render(Map.of("condition", condition)))
                .call()
                .entity(ConditionSummary.class);

    }

    @Override
    public List<ConditionSummary> listRelatedConditions(String symptoms, String model, Long userId) {
        log.info("Listing related conditions for symptoms: {} using model: {}", symptoms, model);
        return clientResolver.resolve(model)
                .prompt()
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, String.valueOf(userId)))
                .user(relatedConditionsTemplate.render(Map.of("symptoms", symptoms)))
                .call()
                .entity(new ParameterizedTypeReference<>() {
                });
    }

    @Override
    public SymptomAnalysis analyzeSymptoms(String symptoms, String model, Long userId) {
        log.info("Analyzing symptoms: {} using model: {}", symptoms, model);

        String message = structuredAnalysisTemplate.render(Map.of("symptoms", symptoms));

        return clientResolver.resolve(model)
                .prompt()
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, String.valueOf(userId)))
                .user(message)
                .call()
                .entity(SymptomAnalysis.class);
    }

    @Override
    public QueryClassification classifyQuery(String query, String model, Long userId) {
        log.info("Classification of query - moedl: {}", model);

        return ChatClient.create(clientResolver.resolveModel(model))
                .prompt()
                .user(queryClassificationTemplate.render(Map.of("query", query)))
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, String.valueOf(userId)))
                .call()
                .entity(QueryClassification.class);
    }

}
