package com.campus.groupbuy.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("活动查询集成测试")
class ActivityApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @Test
    @DisplayName("分页查询返回分页结构")
    void page() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/activities?pageNum=1&pageSize=5"))
                .andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        assertEquals(0, node.get("code").asInt());
        assertTrue(node.get("data").get("total").asLong() > 0);
        assertTrue(node.get("data").get("pages").asInt() >= 1);
    }

    @Test
    @DisplayName("按状态与关键字组合查询")
    void pageWithFilter() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/activities?pageNum=1&pageSize=10&status=1&keyword=菜"))
                .andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        assertEquals(0, node.get("code").asInt());
    }

    @Test
    @DisplayName("按自提点筛选：返回的活动都属于该自提点")
    void pageByPickupPoint() throws Exception {
        // 先从自提点选项接口拿一个真实存在的自提点
        MvcResult optRes = mockMvc.perform(get("/api/activities/pickup-points")).andReturn();
        JsonNode opts = objectMapper.readTree(optRes.getResponse().getContentAsString());
        assertEquals(0, opts.get("code").asInt());
        assertTrue(opts.get("data").size() > 0, "演示数据里没有带活动的自提点");
        long pointId = opts.get("data").get(0).get("id").asLong();

        MvcResult result = mockMvc.perform(
                        get("/api/activities?pageNum=1&pageSize=50&pickupPointId=" + pointId))
                .andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        assertEquals(0, node.get("code").asInt());
        JsonNode list = node.get("data").get("list");
        assertTrue(list.size() > 0, "该自提点应该有活动");
        for (JsonNode item : list) {
            assertEquals(pointId, item.get("pickupPointId").asLong(),
                    "筛选后出现别的自提点的活动：" + item.toString());
        }
    }

    @Test
    @DisplayName("活动详情返回商品信息")
    void detail() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/activities/1")).andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        assertEquals(0, node.get("code").asInt());
        assertTrue(node.get("data").get("productName").asText().length() > 0);
    }

    @Test
    @DisplayName("不存在的活动返回 40401")
    void detailNotFound() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/activities/999999")).andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        assertEquals(40401, node.get("code").asInt());
    }
}
