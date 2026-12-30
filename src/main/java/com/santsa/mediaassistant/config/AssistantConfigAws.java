package com.santsa.mediaassistant.config;

import lombok.RequiredArgsConstructor;

import java.io.IOException;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.google.genai.GoogleGenAiChatModel;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
@Profile("aws")
@RequiredArgsConstructor
public class AssistantConfigAws {

    private final AssistantChatClientFactory chatClientFactory;

    @Bean("geminiClient")
    ChatClient geminiClient(GoogleGenAiChatModel chatModel,
            @Qualifier("googleVectorStore") ObjectProvider<VectorStore> vectorStoreProvider)
            throws IOException {
        return chatClientFactory.create(chatModel, vectorStoreProvider);
    }

    @Bean("googleVectorStore")
    VectorStore googleVectorStore(
            @Qualifier("googleGenAiTextEmbedding") EmbeddingModel embeddingModel,
            JdbcTemplate jdbcTemplate) {
        return PgVectorStore
                .builder(jdbcTemplate, embeddingModel)
                .dimensions(3072)
                .indexType(PgVectorStore.PgIndexType.NONE)
                .initializeSchema(true)
                .vectorTableName("medassistant_google")
                .build();
    }

}
