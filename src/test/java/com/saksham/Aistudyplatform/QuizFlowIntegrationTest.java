package com.saksham.Aistudyplatform;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import java.util.UUID;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.saksham.Aistudyplatform.ai.QuizGenerator;
import com.saksham.Aistudyplatform.dto.GeneratedQuizPayload;
import com.saksham.Aistudyplatform.dto.QuizQuestionRequest;
import static org.mockito.Mockito.*;

@SpringBootTest
@Transactional
class QuizFlowIntegrationTest {
    @Autowired private WebApplicationContext context;
    @Autowired private FilterChainProxy securityFilter;
    private final ObjectMapper mapper = new ObjectMapper();
    private MockMvc mvc;
    @MockitoBean private QuizGenerator quizGenerator;

    @BeforeEach void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(securityFilter).build();
    }

    @Test void ownerCanCreateTakeAndReviewQuizAndTopicDeleteCleansItUp() throws Exception {
        String suffix = UUID.randomUUID().toString();
        String emailA = "quiz-a-" + suffix + "@example.com";
        String emailB = "quiz-b-" + suffix + "@example.com";
        String password = "test-password-123";
        register(emailA, password); String tokenA = login(emailA, password);
        long topicId = createTopic(tokenA);
        MvcResult created = mvc.perform(post("/api/topics/{id}/quizzes", topicId)
                        .header("Authorization", "Bearer " + tokenA).contentType(MediaType.APPLICATION_JSON)
                        .content(quizJson()))
                .andExpect(status().isCreated()).andReturn();
        JsonNode quiz = mapper.readTree(created.getResponse().getContentAsString());
        long quizId = quiz.path("id").asLong();
        JsonNode questions = quiz.path("questions");
        assertEquals(5, questions.size());
        assertFalse(questions.get(0).has("correctOptionIndex"));
        assertFalse(questions.get(0).has("explanation"));

        String partial = "{\"answers\":[{\"questionId\":" + questions.get(0).path("id").asLong()
                + ",\"selectedOptionIndex\":0}]}";
        mvc.perform(post("/api/quizzes/{id}/attempts", quizId)
                        .header("Authorization", "Bearer " + tokenA).contentType(MediaType.APPLICATION_JSON).content(partial))
                .andExpect(status().isBadRequest());

        StringBuilder answers = new StringBuilder("{\"answers\":[");
        for (int i = 0; i < questions.size(); i++) {
            if (i > 0) answers.append(',');
            answers.append("{\"questionId\":").append(questions.get(i).path("id").asLong())
                    .append(",\"selectedOptionIndex\":0}");
        }
        answers.append("]}");
        MvcResult attempt = mvc.perform(post("/api/quizzes/{id}/attempts", quizId)
                        .header("Authorization", "Bearer " + tokenA).contentType(MediaType.APPLICATION_JSON).content(answers.toString()))
                .andExpect(status().isOk()).andReturn();
        JsonNode score = mapper.readTree(attempt.getResponse().getContentAsString());
        assertEquals(5, score.path("correctCount").asInt());
        assertEquals(5, score.path("questionCount").asInt());
        JsonNode history = mapper.readTree(mvc.perform(get("/api/quizzes/{id}/attempts", quizId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertEquals(1, history.size());
        JsonNode quizList = mapper.readTree(mvc.perform(get("/api/topics/{id}/quizzes", topicId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertEquals(1, quizList.get(0).path("attemptCount").asInt());
        assertEquals(5, quizList.get(0).path("latestCorrectCount").asInt());
        mvc.perform(put("/api/quizzes/{id}", quizId)
                        .header("Authorization", "Bearer " + tokenA).contentType(MediaType.APPLICATION_JSON).content(quizJson()))
                .andExpect(status().isConflict());

        register(emailB, password); String tokenB = login(emailB, password);
        mvc.perform(get("/api/quizzes/{id}", quizId).header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/quizzes/{id}/attempts", quizId).header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON).content(answers.toString()))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/topics/{id}", topicId).header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/quizzes/{id}", quizId).header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNotFound());
        TestTransaction.flagForRollback();
    }

    @Test void generatedQuizUsesLatestNoteAndSurvivesSourceNoteDeletion() throws Exception {
        String suffix = UUID.randomUUID().toString();
        String emailA = "quiz-ai-a-" + suffix + "@example.com";
        String emailB = "quiz-ai-b-" + suffix + "@example.com";
        String password = "test-password-123";
        register(emailA, password);
        String tokenA = login(emailA, password);
        long topicId = createTopic(tokenA);
        MvcResult noteResult = mvc.perform(post("/api/topics/{id}/notes", topicId)
                        .header("Authorization", "Bearer " + tokenA).contentType(MediaType.APPLICATION_JSON)
                        .content(noteJson()))
                .andExpect(status().isCreated()).andReturn();
        long noteId = mapper.readTree(noteResult.getResponse().getContentAsString()).path("id").asLong();
        when(quizGenerator.generate(anyString(), anyString(), anyString())).thenReturn(generatedQuiz());

        MvcResult generated = mvc.perform(post("/api/topics/{id}/quizzes/generate", topicId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isCreated()).andReturn();
        JsonNode quiz = mapper.readTree(generated.getResponse().getContentAsString());
        long quizId = quiz.path("id").asLong();
        assertEquals("AI", quiz.path("source").asText());
        assertEquals(noteId, quiz.path("sourceNoteId").asLong());
        assertEquals(5, quiz.path("questions").size());

        register(emailB, password);
        String tokenB = login(emailB, password);
        mvc.perform(post("/api/topics/{id}/quizzes/generate", topicId).header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());
        verify(quizGenerator, times(1)).generate(anyString(), anyString(), anyString());

        mvc.perform(delete("/api/notes/{id}", noteId).header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNoContent());
        MvcResult quizAfterNoteDelete = mvc.perform(get("/api/quizzes/{id}", quizId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk()).andReturn();
        assertTrue(mapper.readTree(quizAfterNoteDelete.getResponse().getContentAsString()).path("sourceNoteId").isNull());
        TestTransaction.flagForRollback();
    }

    private void register(String email, String password) throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(new Registration("Quiz Test", email, password))))
                .andExpect(status().isCreated());
    }
    private String login(String email, String password) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(new Login(email, password)))).andExpect(status().isOk()).andReturn();
        return mapper.readTree(result.getResponse().getContentAsString()).path("token").asText();
    }
    private long createTopic(String token) throws Exception {
        MvcResult result = mvc.perform(post("/api/topics").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"subject\":\"Java\",\"topic\":\"Quiz topic\"}"))
                .andExpect(status().isOk()).andReturn();
        return mapper.readTree(result.getResponse().getContentAsString()).path("id").asLong();
    }
    private String quizJson() {
        StringBuilder json = new StringBuilder("{\"title\":\"Basic quiz\",\"questions\":[");
        for (int i = 0; i < 5; i++) {
            if (i > 0) json.append(',');
            json.append("{\"prompt\":\"Question ").append(i).append("?\",\"options\":[\"A\",\"B\",\"C\",\"D\"],\"correctOptionIndex\":0,\"explanation\":\"Because A\"}");
        }
        return json.append("]}").toString();
    }
    private String noteJson() {
        return "{\"title\":\"Collections\",\"summary\":\"Lists and sets\","
                + "\"keyConcepts\":[\"List\"],\"examples\":[\"ArrayList\"],"
                + "\"practiceQuestions\":[\"Compare list and set\"]}";
    }
    private GeneratedQuizPayload generatedQuiz() {
        GeneratedQuizPayload payload = new GeneratedQuizPayload();
        payload.setTitle("AI Collections Quiz");
        payload.setQuestions(java.util.stream.IntStream.range(0, 5).mapToObj(i -> {
            QuizQuestionRequest question = new QuizQuestionRequest();
            question.setPrompt("Question " + i + "?");
            question.setOptions(List.of("A", "B", "C", "D"));
            question.setCorrectOptionIndex(0);
            return question;
        }).toList());
        return payload;
    }
    private record Registration(String name, String email, String password) { }
    private record Login(String email, String password) { }
}
