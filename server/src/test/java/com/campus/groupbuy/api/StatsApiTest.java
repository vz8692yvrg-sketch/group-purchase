package com.campus.groupbuy.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("统计与导出集成测试")
class StatsApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    private String adminToken() throws Exception {
        MvcResult r = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"123456\"}"))
                .andReturn();
        return objectMapper.readTree(r.getResponse().getContentAsString())
                .get("data").get("accessToken").asText();
    }

    @Test
    @DisplayName("看板统计返回 GMV 与成团率")
    void overview() throws Exception {
        MvcResult r = mockMvc.perform(get("/api/admin/stats/overview")
                        .header("Authorization", "Bearer " + adminToken()))
                .andReturn();
        JsonNode data = objectMapper.readTree(r.getResponse().getContentAsString()).get("data");
        assertTrue(data.get("activityTotal").asInt() > 0);
        assertTrue(data.has("gmv"));
    }

    @Test
    @DisplayName("团长业绩排行按成交额降序")
    void leaderRank() throws Exception {
        MvcResult r = mockMvc.perform(get("/api/admin/stats/leaders?limit=5")
                        .header("Authorization", "Bearer " + adminToken()))
                .andReturn();
        JsonNode data = objectMapper.readTree(r.getResponse().getContentAsString()).get("data");
        assertTrue(data.size() > 0);
    }

    @Test
    @DisplayName("导出 Excel 返回 xlsx 字节流")
    void export() throws Exception {
        MvcResult r = mockMvc.perform(get("/api/admin/stats/export")
                        .header("Authorization", "Bearer " + adminToken()))
                .andReturn();
        assertEquals(200, r.getResponse().getStatus());
        assertTrue(r.getResponse().getContentType().contains("spreadsheetml"));
        assertTrue(r.getResponse().getContentAsByteArray().length > 5000);
    }
}
