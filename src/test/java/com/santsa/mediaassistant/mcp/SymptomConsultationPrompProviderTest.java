package com.santsa.mediaassistant.mcp;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.util.ReflectionTestUtils;

import io.modelcontextprotocol.spec.McpSchema;

class SymptomConsultationPrompProviderTest {

    private final SymptomConsultationPrompProvider provider = new SymptomConsultationPrompProvider();

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(provider, "symptomConsultationResource",
                new ClassPathResource("prompts/mcp/symptom-consultation.st"));
        provider.init();
    }

    @Test
    void symptomConsultation_buildsSingleUserMessageWithSymptomAndDisclaimer() {
        McpSchema.GetPromptResult result = provider.symptomConsultation("migraine");

        assertThat(result.description()).isEqualTo("Inquiry regarding symptoms");
        assertThat(result.messages()).hasSize(1);
        McpSchema.PromptMessage message = result.messages().getFirst();
        assertThat(message.role()).isEqualTo(McpSchema.Role.USER);
        assertThat(((McpSchema.TextContent) message.content()).text()).isEqualToNormalizingNewlines("""
                I need educational guidance on the following symptom: migraine.

                Please include:
                - Possible common causes
                - When to consult a professional
                - Recommended medical specialty
                Remember that this information is for educational purposes only and does not replace
                an in-person medical consultation.
                """);
    }
}
