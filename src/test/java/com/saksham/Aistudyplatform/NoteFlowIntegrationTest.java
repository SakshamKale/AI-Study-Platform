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
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest
@Transactional
class NoteFlowIntegrationTest {

    @Autowired
    private WebApplicationContext applicationContext;

    @Autowired
    private FilterChainProxy springSecurityFilterChain;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private MockMvc mockMvc;

    @BeforeEach
    void setUpMockMvc() {
        mockMvc = MockMvcBuilders.webAppContextSetup(applicationContext)
                .addFilters(springSecurityFilterChain)
                .build();
    }

    @Test
    void notesAreOwnedValidatedAndDeletedWithTheirTopic() throws Exception {
        String userAEmail = "note-a-" + UUID.randomUUID() + "@example.com";
        String userBEmail = "note-b-" + UUID.randomUUID() + "@example.com";
        String password = "test-password-123";

        register(userAEmail, password);
        String userAToken = login(userAEmail, password);
        long topicId = createImportantTopic(userAToken);

        long noteId = createNote(userAToken, topicId, "Lists");
        listNotes(userAToken, topicId);
        getNote(userAToken, noteId);
        updateNote(userAToken, noteId, "Updated Lists");

        mockMvc.perform(post("/api/topics/{topicId}/notes", topicId)
                        .header("Authorization", "Bearer " + userAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"\"}"))
                .andExpect(status().isBadRequest());

        register(userBEmail, password);
        String userBToken = login(userBEmail, password);
        assertUserBCannotAccessUserANotes(userBToken, topicId, noteId);

        mockMvc.perform(delete("/api/notes/{noteId}", noteId)
                        .header("Authorization", "Bearer " + userAToken))
                .andExpect(status().isNoContent());

        long noteToCleanUpId = createNote(userAToken, topicId, "Topic cleanup note");

        mockMvc.perform(delete("/api/topics/{topicId}", topicId)
                        .header("Authorization", "Bearer " + userAToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/topics/{topicId}", topicId)
                        .header("Authorization", "Bearer " + userAToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/notes/{noteId}", noteToCleanUpId)
                        .header("Authorization", "Bearer " + userAToken))
                .andExpect(status().isNotFound());

        TestTransaction.flagForRollback();
    }

    private void assertUserBCannotAccessUserANotes(
            String userBToken, long topicId, long noteId) throws Exception {
        mockMvc.perform(post("/api/topics/{topicId}/notes", topicId)
                        .header("Authorization", "Bearer " + userBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(noteRequestJson("Blocked")))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/topics/{topicId}/notes", topicId)
                        .header("Authorization", "Bearer " + userBToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/notes/{noteId}", noteId)
                        .header("Authorization", "Bearer " + userBToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/notes/{noteId}", noteId)
                        .header("Authorization", "Bearer " + userBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(noteRequestJson("Blocked update")))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/notes/{noteId}", noteId)
                        .header("Authorization", "Bearer " + userBToken))
                .andExpect(status().isNotFound());
    }

    private void register(String email, String password) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RegistrationRequest(
                                "Integration Test", email, password))))
                .andExpect(status().isCreated());
    }

    private String login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(email, password))))
                .andExpect(status().isOk())
                .andReturn();

        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("token").asText();
    }

    private long createImportantTopic(String token) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/topics")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subject\":\"Java\",\"topic\":\"Collections\",\"important\":true}"))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        assertTrue(response.path("important").asBoolean());
        return response.path("id").asLong();
    }

    private long createNote(String token, long topicId, String title) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/topics/{topicId}/notes", topicId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(noteRequestJson(title)))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        assertEquals("MANUAL", response.path("source").asText());
        return response.path("id").asLong();
    }

    private void listNotes(String token, long topicId) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/topics/{topicId}/notes", topicId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();

        assertEquals(1, objectMapper.readTree(result.getResponse().getContentAsString()).size());
    }

    private void getNote(String token, long noteId) throws Exception {
        mockMvc.perform(get("/api/notes/{noteId}", noteId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    private void updateNote(String token, long noteId, String title) throws Exception {
        MvcResult result = mockMvc.perform(put("/api/notes/{noteId}", noteId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(noteRequestJson(title)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        assertEquals(title, response.path("title").asText());
        assertEquals("MANUAL", response.path("source").asText());
    }

    private String noteRequestJson(String title) {
        return "{\"title\":\"" + title + "\",\"summary\":\"Summary\","
                + "\"keyConcepts\":[\"Concept\"],\"examples\":[\"Example\"],"
                + "\"practiceQuestions\":[\"Question\"],\"diagram\":\"\"}";
    }

    private record RegistrationRequest(String name, String email, String password) { }

    private record LoginRequest(String email, String password) { }
}
