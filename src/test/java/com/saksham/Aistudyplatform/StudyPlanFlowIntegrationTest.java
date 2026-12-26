package com.saksham.Aistudyplatform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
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
class StudyPlanFlowIntegrationTest {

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
    void savedPlanPersistsAndIsVisibleOnlyToItsOwner() throws Exception {
        String userAEmail = "study-plan-a-" + UUID.randomUUID() + "@example.com";
        String userBEmail = "study-plan-b-" + UUID.randomUUID() + "@example.com";
        String password = "test-password-123";
        register(userAEmail, password);
        String userAToken = login(userAEmail, password);

        LocalDate examDate = LocalDate.now().plusDays(10);
        MvcResult createResult = mockMvc.perform(post("/api/study-plans")
                        .header("Authorization", "Bearer " + userAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"examDate":"%s","sessions":[
                                  {"studyDate":"%s","startTime":"17:00:00","endTime":"18:00:00",
                                   "topicName":"Java — Collections","goal":"Review maps and sets"}
                                ]}
                                """.formatted(examDate, examDate.minusDays(1))))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode created = objectMapper.readTree(createResult.getResponse().getContentAsString());
        long planId = created.path("id").asLong();
        assertTrue(planId > 0);
        assertEquals("Java — Collections", created.path("sessions").get(0).path("topicName").asText());

        mockMvc.perform(get("/api/study-plans")
                        .header("Authorization", "Bearer " + userAToken))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$[0].id")
                        .value(planId));

        mockMvc.perform(get("/api/study-plans/{id}", planId)
                        .header("Authorization", "Bearer " + userAToken))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.sessions[0].goal")
                        .value("Review maps and sets"));

        register(userBEmail, password);
        String userBToken = login(userBEmail, password);
        mockMvc.perform(get("/api/study-plans/{id}", planId)
                        .header("Authorization", "Bearer " + userBToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/study-plans/{id}", planId)
                        .header("Authorization", "Bearer " + userBToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/study-plans/{id}", planId)
                        .header("Authorization", "Bearer " + userAToken))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/study-plans/{id}", planId)
                        .header("Authorization", "Bearer " + userAToken))
                .andExpect(status().isNotFound());

        TestTransaction.flagForRollback();
    }

    private void register(String email, String password) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new RegistrationRequest("Study Plan Test", email, password))))
                .andExpect(status().isCreated());
    }

    private String login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(email, password))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("token").asText();
    }

    private record RegistrationRequest(String name, String email, String password) { }

    private record LoginRequest(String email, String password) { }
}
