package com.saksham.Aistudyplatform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.saksham.Aistudyplatform.ai.FlashcardGenerator;
import com.saksham.Aistudyplatform.dto.FlashcardRequest;
import com.saksham.Aistudyplatform.dto.GeneratedFlashcardsPayload;
import com.saksham.Aistudyplatform.exception.AiTimeoutException;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest
@Transactional
class FlashcardFlowIntegrationTest {
    @Autowired private WebApplicationContext context;
    @Autowired private FilterChainProxy securityFilter;
    private final ObjectMapper mapper = new ObjectMapper();
    private MockMvc mvc;
    @MockitoBean private FlashcardGenerator flashcardGenerator;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(securityFilter).build();
    }

    @Test
    void ownerCanCreateReviewEditAndDeleteFlashcardsWithOwnerIsolation() throws Exception {
        String suffix = UUID.randomUUID().toString();
        String emailA = "flashcard-a-" + suffix + "@example.com";
        String emailB = "flashcard-b-" + suffix + "@example.com";
        String password = "test-password-123";
        register(emailA, password);
        String tokenA = login(emailA, password);
        long topicId = createTopic(tokenA);

        long cardId = createCard(tokenA, topicId);
        JsonNode listed = mapper.readTree(mvc.perform(get("/api/topics/{id}/flashcards", topicId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertEquals(1, listed.size());
        assertEquals(cardId, listed.get(0).path("id").asLong());

        mvc.perform(post("/api/flashcards/{id}/reviews", cardId)
                        .header("Authorization", "Bearer " + tokenA).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":\"GOOD\"}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/flashcards/{id}/reviews", cardId)
                        .header("Authorization", "Bearer " + tokenA).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":\"HARD\"}"))
                .andExpect(status().isCreated());

        mvc.perform(put("/api/flashcards/{id}", cardId)
                        .header("Authorization", "Bearer " + tokenA).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"front\":\"Updated question\",\"back\":\"Updated answer\"}"))
                .andExpect(status().isOk());
        JsonNode history = mapper.readTree(mvc.perform(get("/api/flashcards/{id}/reviews", cardId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertEquals(2, history.size());
        assertTrue(history.findValuesAsText("rating").contains("GOOD"));
        assertTrue(history.findValuesAsText("rating").contains("HARD"));

        register(emailB, password);
        String tokenB = login(emailB, password);
        mvc.perform(get("/api/flashcards/{id}", cardId).header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/flashcards/{id}/reviews", cardId)
                        .header("Authorization", "Bearer " + tokenB).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":\"EASY\"}"))
                .andExpect(status().isNotFound());

        long secondCardId = createCard(tokenA, topicId);
        mvc.perform(post("/api/flashcards/{id}/reviews", secondCardId)
                        .header("Authorization", "Bearer " + tokenA).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":\"AGAIN\"}"))
                .andExpect(status().isCreated());

        mvc.perform(delete("/api/flashcards/{id}", cardId).header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/flashcards/{id}/reviews", cardId).header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNotFound());

        mvc.perform(delete("/api/topics/{id}", topicId).header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/flashcards/{id}", secondCardId).header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNotFound());
        TestTransaction.flagForRollback();
    }

    @Test
    void aiGenerationUsesSavedNoteAppendsCardsAndDoesNotSaveAfterProviderFailure() throws Exception {
        String suffix = UUID.randomUUID().toString();
        String emailA = "flashcard-ai-a-" + suffix + "@example.com";
        String emailB = "flashcard-ai-b-" + suffix + "@example.com";
        String password = "test-password-123";
        register(emailA, password);
        String tokenA = login(emailA, password);
        long topicId = createTopic(tokenA);
        long existingCardId = createCard(tokenA, topicId);
        mvc.perform(post("/api/topics/{id}/notes", topicId)
                        .header("Authorization", "Bearer " + tokenA).contentType(MediaType.APPLICATION_JSON)
                        .content(noteJson()))
                .andExpect(status().isCreated());

        when(flashcardGenerator.generate(anyString(), anyString(), anyString())).thenReturn(generatedCards());
        MvcResult generated = mvc.perform(post("/api/topics/{id}/flashcards/generate", topicId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isCreated()).andReturn();
        JsonNode createdCards = mapper.readTree(generated.getResponse().getContentAsString());
        assertEquals(5, createdCards.size());
        JsonNode deck = mapper.readTree(mvc.perform(get("/api/topics/{id}/flashcards", topicId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertEquals(6, deck.size());
        assertTrue(containsCardId(deck, existingCardId));

        when(flashcardGenerator.generate(anyString(), anyString(), anyString()))
                .thenThrow(new AiTimeoutException("timed out"));
        mvc.perform(post("/api/topics/{id}/flashcards/generate", topicId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isGatewayTimeout());
        JsonNode deckAfterFailure = mapper.readTree(mvc.perform(get("/api/topics/{id}/flashcards", topicId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertEquals(6, deckAfterFailure.size());

        register(emailB, password);
        String tokenB = login(emailB, password);
        mvc.perform(post("/api/topics/{id}/flashcards/generate", topicId)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());
        verify(flashcardGenerator, times(2)).generate(anyString(), anyString(), anyString());
        TestTransaction.flagForRollback();
    }

    private void register(String email, String password) throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(new Registration("Flashcard Test", email, password))))
                .andExpect(status().isCreated());
    }

    private String login(String email, String password) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(new Login(email, password))))
                .andExpect(status().isOk()).andReturn();
        return mapper.readTree(result.getResponse().getContentAsString()).path("token").asText();
    }

    private long createTopic(String token) throws Exception {
        MvcResult result = mvc.perform(post("/api/topics").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subject\":\"Java\",\"topic\":\"Flashcard topic\"}"))
                .andExpect(status().isOk()).andReturn();
        return mapper.readTree(result.getResponse().getContentAsString()).path("id").asLong();
    }

    private long createCard(String token, long topicId) throws Exception {
        MvcResult result = mvc.perform(post("/api/topics/{id}/flashcards", topicId)
                        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"front\":\"What is a List?\",\"back\":\"An ordered collection.\"}"))
                .andExpect(status().isCreated()).andReturn();
        return mapper.readTree(result.getResponse().getContentAsString()).path("id").asLong();
    }

    private String noteJson() {
        return "{\"title\":\"Collection notes\",\"summary\":\"Lists preserve order.\","
                + "\"keyConcepts\":[\"List\"],\"examples\":[\"ArrayList\"],"
                + "\"practiceQuestions\":[\"How does a list preserve order?\"]}";
    }

    private GeneratedFlashcardsPayload generatedCards() {
        GeneratedFlashcardsPayload payload = new GeneratedFlashcardsPayload();
        payload.setFlashcards(java.util.stream.IntStream.range(0, 5).mapToObj(i -> {
            FlashcardRequest card = new FlashcardRequest();
            card.setFront("Generated question " + i + "?");
            card.setBack("Generated answer " + i);
            return card;
        }).toList());
        return payload;
    }

    private boolean containsCardId(JsonNode cards, long cardId) {
        for (JsonNode card : cards) {
            if (card.path("id").asLong() == cardId) {
                return true;
            }
        }
        return false;
    }

    private record Registration(String name, String email, String password) { }
    private record Login(String email, String password) { }
}
