package com.santsa.mediaassistant.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.ai.google.genai.GoogleGenAiChatModel;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.io.ClassPathResource;

import com.santsa.mediaassistant.service.AppointmentService;
import com.santsa.mediaassistant.service.DoctorService;
import com.santsa.mediaassistant.service.DrugInfoService;
import com.santsa.mediaassistant.service.PatientService;
import com.santsa.mediaassistant.support.FakeChatModel;
import com.santsa.mediaassistant.tools.AppointmentBookingTool;
import com.santsa.mediaassistant.tools.AppointmentSearchTool;
import com.santsa.mediaassistant.tools.DoctorInfoTool;
import com.santsa.mediaassistant.tools.DrugInfoTool;
import com.santsa.mediaassistant.tools.PatientInfoTool;

/** Every ChatClient, in both profiles, must be built the same way: prompt, tools, audit and RAG. */
@ExtendWith(OutputCaptureExtension.class)
class AssistantChatClientsTest {

    enum Client { DEV_GEMINI, DEV_OLLAMA, AWS_GEMINI }

    private final FakeChatModel model = new FakeChatModel("answer");
    private final VectorStore vectorStore = mock(VectorStore.class);
    private AnnotationConfigApplicationContext context;

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigApplicationContext();
        context.registerBean(AppointmentService.class, () -> mock(AppointmentService.class));
        context.registerBean(DoctorService.class, () -> mock(DoctorService.class));
        context.registerBean(PatientService.class, () -> mock(PatientService.class));
        context.registerBean(DrugInfoService.class, () -> mock(DrugInfoService.class));
        context.register(AppointmentSearchTool.class, DoctorInfoTool.class, PatientInfoTool.class,
                DrugInfoTool.class, AppointmentBookingTool.class, MedicalAuditAdvisor.class,
                AssistantChatClientFactory.class);
        context.refresh();
    }

    @AfterEach
    void tearDown() {
        context.close();
    }

    @ParameterizedTest
    @EnumSource
    void client_sendsSystemPromptWithCurrentDateAndTheFiveTools(Client client) throws IOException {
        create(client, false).prompt().user("question").call().content();

        String template = new ClassPathResource("prompts/system-prompt.st")
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(model.lastSystemText())
                .isEqualTo(template.replace("{currentDate}", LocalDate.now().toString()));
        assertThat(model.lastToolNames()).containsExactly("searchAppointments", "searchDoctors",
                "getPatientInfo", "getDrugInfo", "bookAppointment");
    }

    @ParameterizedTest
    @EnumSource
    void client_withoutVectorStore_sendsQuestionUnchanged(Client client) throws IOException {
        create(client, false).prompt().user("question").call().content();

        assertThat(model.lastUserText()).isEqualTo("question");
    }

    @ParameterizedTest
    @EnumSource
    void client_withVectorStore_auditsOriginalQuestionThenSendsRagTemplate(Client client, CapturedOutput output)
            throws IOException {
        when(vectorStore.similaritySearch(any(SearchRequest.class)))
                .thenReturn(List.of(new Document("retrieved text")));

        create(client, true).prompt().user("question").call().content();

        ArgumentCaptor<SearchRequest> request = ArgumentCaptor.forClass(SearchRequest.class);
        verify(vectorStore).similaritySearch(request.capture());
        assertThat(request.getValue().getQuery()).isEqualTo("question");
        assertThat(request.getValue().getTopK()).isEqualTo(3);
        assertThat(request.getValue().getSimilarityThreshold()).isEqualTo(0.7);
        // Current behavior: the RAG template has no {query}, so it replaces the user's question.
        assertThat(model.lastUserText()).isEqualToNormalizingNewlines("""
                Context of medical documents (use it if it is relevant to the question):
                retrieved text
                If the information is not in the documents,
                you can use your tools or your general knowledge to answer.""");
        assertThat(output).containsOnlyOnce("| question=question" + System.lineSeparator());
    }

    @ParameterizedTest
    @EnumSource
    void client_withVectorStoreAndNoMatches_stillSendsRagTemplate(Client client) throws IOException {
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of());

        create(client, true).prompt().user("question").call().content();

        assertThat(model.lastUserText()).isEqualToNormalizingNewlines("""
                Context of medical documents (use it if it is relevant to the question):
                If the information is not in the documents,
                you can use your tools or your general knowledge to answer.""");
    }

    private ChatClient create(Client client, boolean withVectorStore) throws IOException {
        StaticListableBeanFactory stores = new StaticListableBeanFactory();
        if (withVectorStore) {
            stores.addBean("store", vectorStore);
        }
        ObjectProvider<VectorStore> provider = stores.getBeanProvider(VectorStore.class);

        return switch (client) {
            case DEV_GEMINI -> config(AssistantConfig.class)
                    .geminiClient(delegating(GoogleGenAiChatModel.class, GoogleGenAiChatOptions.builder().build()), provider);
            case DEV_OLLAMA -> config(AssistantConfig.class)
                    .ollamaClient(delegating(OllamaChatModel.class, OllamaChatOptions.builder().build()), provider);
            case AWS_GEMINI -> config(AssistantConfigAws.class)
                    .geminiClient(delegating(GoogleGenAiChatModel.class, GoogleGenAiChatOptions.builder().build()), provider);
        };
    }

    /** Plain (non-CGLIB) instance, so that @Bean methods can be called directly. */
    private <T> T config(Class<T> type) {
        return context.getAutowireCapableBeanFactory().createBean(type);
    }

    private <T extends ChatModel> T delegating(Class<T> type, ChatOptions options) {
        T mock = mock(type);
        doReturn(options).when(mock).getOptions();
        when(mock.call(any(Prompt.class))).thenAnswer(i -> model.call(i.<Prompt>getArgument(0)));
        return mock;
    }
}
