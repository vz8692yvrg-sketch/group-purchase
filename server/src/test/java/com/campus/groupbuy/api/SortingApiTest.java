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
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@DisplayName("分拣单接口")
class SortingApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    private String token(String username) throws Exception {
        MvcResult r = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"123456\"}"))
                .andReturn();
        return objectMapper.readTree(r.getResponse().getContentAsString())
                .get("data").get("accessToken").asText();
    }

    /** 取该团长自己发起的第一个活动 */
    private long ownedActivity(String tk) throws Exception {
        MvcResult r = mockMvc.perform(get("/api/activities?pageNum=1&pageSize=1&scope=mine")
                        .header("Authorization", "Bearer " + tk))
                .andReturn();
        JsonNode list = objectMapper.readTree(r.getResponse().getContentAsString())
                .get("data").get("list");
        assertTrue(list.size() > 0, "团长应当至少有一场自己发起的活动");
        return list.get(0).get("id").asLong();
    }

    @Test
    @DisplayName("团长能看自己活动的分拣单，数量与订单数一致")
    void leaderSeesOwnSorting() throws Exception {
        String tk = token("leader01");
        long activityId = ownedActivity(tk);
        MvcResult r = mockMvc.perform(get("/api/leader/activities/" + activityId + "/sorting")
                        .header("Authorization", "Bearer " + tk))
                .andReturn();
        JsonNode data = objectMapper.readTree(r.getResponse().getContentAsString()).get("data");
        assertNotNull(data);
        assertEquals(activityId, data.get("activityId").asLong());
        assertEquals(data.get("orderCount").asInt(), data.get("rows").size());
        int sum = 0;
        for (JsonNode row : data.get("rows")) {
            sum += row.get("quantity").asInt();
            assertNotNull(row.get("verifyCode").asText());
        }
        assertEquals(sum, data.get("totalQuantity").asInt());
        assertEquals(data.get("orderCount").asInt(),
                data.get("pendingCount").asInt() + data.get("verifiedCount").asInt());
    }

    @Test
    @DisplayName("团长看别人活动的分拣单返回 403")
    void cannotSeeOthersSorting() throws Exception {
        long activityId = ownedActivity(token("leader01"));
        String other = token("leader02");
        MvcResult r = mockMvc.perform(get("/api/leader/activities/" + activityId + "/sorting")
                        .header("Authorization", "Bearer " + other))
                .andReturn();
        assertEquals(40301, objectMapper.readTree(r.getResponse().getContentAsString())
                .get("code").asInt());
    }

    @Test
    @DisplayName("居民不能访问分拣单")
    void residentForbidden() throws Exception {
        long activityId = ownedActivity(token("leader01"));
        String tk = token("user03");
        MvcResult r = mockMvc.perform(get("/api/leader/activities/" + activityId + "/sorting")
                        .header("Authorization", "Bearer " + tk))
                .andReturn();
        assertEquals(403, r.getResponse().getStatus());
    }

    @Test
    @DisplayName("导出分拣单返回 xlsx 字节流")
    void exportSorting() throws Exception {
        String tk = token("leader01");
        long activityId = ownedActivity(tk);
        MvcResult r = mockMvc.perform(get("/api/leader/activities/" + activityId + "/sorting/export")
                        .header("Authorization", "Bearer " + tk))
                .andReturn();
        assertEquals(200, r.getResponse().getStatus());
        assertTrue(r.getResponse().getContentType().contains("spreadsheetml"));
        assertTrue(r.getResponse().getContentAsByteArray().length > 2000);
    }
}
