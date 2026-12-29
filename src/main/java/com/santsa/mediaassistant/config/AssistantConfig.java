package com.santsa.mediaassistant.config;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;

import java.io.IOException;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.google.genai.GoogleGenAiChatModel;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.restclient.RestClientCustomizer;
import org.springframework.boot.webclient.WebClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;

import org.springframework.ai.chroma.vectorstore.ChromaApi;
import org.springframework.ai.chroma.vectorstore.ChromaVectorStore;
import org.springframework.ai.embedding.EmbeddingModel;

import lombok.RequiredArgsConstructor;

import org.springframework.context.annotation.Profile;

@Configuration
@Profile ("!aws")
@RequiredArgsConstructor
public class AssistantConfig {

        private final AssistantChatClientFactory chatClientFactory;

        @Bean("geminiClient")
        ChatClient geminiClient(GoogleGenAiChatModel chatModel,
                        @Qualifier("googleVectorStore") ObjectProvider<VectorStore> vectorStoreProvider)
                        throws IOException {
                return chatClientFactory.create(chatModel, vectorStoreProvider);
        }

        @Bean
        @Profile("ollama & !local")
        RestClientCustomizer ollamaBearerToken(@Value("${spring.ai.ollama.api-key}") String apiKey) {
                return builder -> builder.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey);
        }

        @Bean
        @Profile("ollama & !local")
        WebClientCustomizer ollamaWebClientBearerToken(@Value("${spring.ai.ollama.api-key}") String apiKey) {
                return builder -> builder.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey);
        }

        @Bean("ollamaClient")
        ChatClient ollamaClient(
                        OllamaChatModel chatModel,
                        @Qualifier("ollamaVectorStore") ObjectProvider<VectorStore> vectorStoreProvider)
                        throws IOException {
                return chatClientFactory.create(chatModel, vectorStoreProvider);
        }

        @Bean("googleVectorStore")
        VectorStore googleVectorStore(
                        @Qualifier("googleGenAiTextEmbedding") EmbeddingModel embeddingModel,
                        ChromaApi chromaApi) {
                return ChromaVectorStore
                                .builder(chromaApi, embeddingModel)
                                .collectionName("medassistant_google")
                                .initializeSchema(true)
                                .build();
        }

        @Bean("ollamaVectorStore")
        @Profile("!local")
        VectorStore remoteOllamaVectorStore(
                        @Qualifier("googleVectorStore") VectorStore googleVectorStore) {
                return googleVectorStore;
        }

        @Bean("ollamaVectorStore")
        @Profile("local")
        VectorStore ollamaVectorStore(
                        @Qualifier("ollamaEmbeddingModel") EmbeddingModel embeddingModel,
                        ChromaApi chromaApi) {
                return ChromaVectorStore
                                .builder(chromaApi, embeddingModel)
                                .collectionName("medassistant_ollama")
                                .initializeSchema(true)
                                .build();
        }

        @Bean
        ChromaApi chromaApi(@Value("${spring.ai.vectorstore.chroma.url}") String chromaUrl) {
                return ChromaApi.builder()
                                .baseUrl(chromaUrl)
                                .build();
        }
}
