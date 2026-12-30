package com.cafeaurora;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CorsFlowTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void allowsPreflightFromLocalAndVercelOrigins() throws Exception {
        List<String> origins = List.of(
                "http://localhost:5173",
                "https://cafe-aurora-rho.vercel.app",
                "https://cafe-aurora-hk08da3l6-cael10.vercel.app",
                "https://cafe-aurora-git-main-cael10.vercel.app"
        );

        for (String origin : origins) {
            mockMvc.perform(options("/api/payments/{id}/simulate", "00000000-0000-0000-0000-000000000000")
                            .header("Origin", origin)
                            .header("Access-Control-Request-Method", "POST")
                            .header("Access-Control-Request-Headers", "authorization,content-type"))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Access-Control-Allow-Origin", origin))
                    .andExpect(header().string("Access-Control-Allow-Methods", containsString("POST")));
        }
    }

    @Test
    void rejectsUnknownOriginAndAppliesCorsOnProtectedSimulationFromVercelAlias() throws Exception {
        mockMvc.perform(options("/api/payments/{id}/simulate", "00000000-0000-0000-0000-000000000000")
                        .header("Origin", "https://evil.example.com")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "authorization,content-type"))
                .andExpect(status().isForbidden());

        String loginBody = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"test-admin-password\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = objectMapper.readTree(loginBody).get("accessToken").asText();

        String deploymentOrigin = "https://cafe-aurora-hk08da3l6-cael10.vercel.app";
        mockMvc.perform(post("/api/payments/{id}/simulate", "00000000-0000-0000-0000-000000000000")
                        .header("Origin", deploymentOrigin)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"outcome\":\"PAID\"}"))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Access-Control-Allow-Origin", deploymentOrigin));
    }
}
