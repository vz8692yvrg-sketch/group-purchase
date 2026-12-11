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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@DisplayName("订单接口集成测试")
class OrderApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private org.springframework.data.redis.core.StringRedisTemplate redis;
    @Autowired private org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    /** 测试前清掉该活动的库存/买家/限流缓存，避免上一次测试残留导致假失败 */
    private void resetCache(long activityId) {
        redis.delete("gp:activity:stock:" + activityId);
        redis.delete("gp:activity:buyers:" + activityId);
        redis.delete("gp:limit:order:4");
        redis.delete("gp:limit:order:13");
        redis.delete("gp:limit:order:11");
        redis.delete("gp:limit:order:2");
    }

    private String token(String username) throws Exception {
        MvcResult r = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"123456\"}"))
                .andReturn();
        return objectMapper.readTree(r.getResponse().getContentAsString())
                .get("data").get("accessToken").asText();
    }

    /**
     * 选一场「进行中、还有库存、且该用户没参过团」的活动。
     * 直接用列表第一条会踩到演示数据里早已存在的订单，被 uk_activity_user 判成重复提交。
     */
    private long onSaleActivityId(String username) {
        java.util.List<Long> ids = jdbcTemplate.queryForList(
                "SELECT a.id FROM group_activity a WHERE a.status = 1 AND a.stock > a.sold "
                        + "AND NOT EXISTS (SELECT 1 FROM group_order o JOIN sys_user u ON u.id = o.user_id "
                        + "WHERE o.activity_id = a.id AND u.username = ?) "
                        + "ORDER BY a.id LIMIT 5", Long.class, username);
        assertTrue(!ids.isEmpty(), "库里没有可参团的进行中活动，请先初始化演示数据");
        // 演示数据的截止时间是写死的，跑测试时可能早就过期；这里就地把它拉回「正在进行」，
        // 事务结束后自动回滚，不会污染演示库
        long id = ids.get(0);
        jdbcTemplate.update("UPDATE group_activity SET start_time = DATE_SUB(NOW(), INTERVAL 1 HOUR), "
                + "end_time = DATE_ADD(NOW(), INTERVAL 2 HOUR) WHERE id = ?", id);
        return id;
    }

    private long onSaleActivityId() {
        return onSaleActivityId("user10");
    }

    @Test
    @DisplayName("未登录下单返回 401")
    void orderWithoutToken() throws Exception {
        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activityId\":1,\"quantity\":1}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("居民参团下单成功返回订单号")
    void orderSuccess() throws Exception {
        long activityId = onSaleActivityId();
        resetCache(activityId);
        String tk = token("user10");
        MvcResult r = mockMvc.perform(post("/api/orders")
                        .header("Authorization", "Bearer " + tk)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activityId\":" + activityId + ",\"quantity\":1}"))
                .andReturn();
        JsonNode node = objectMapper.readTree(r.getResponse().getContentAsString());
        assertEquals(0, node.get("code").asInt(), node.toString());
        assertTrue(node.get("data").asLong() > 0);
    }

    @Test
    @DisplayName("管理员不能下单（越权 403）")
    void adminCannotOrder() throws Exception {
        long activityId = onSaleActivityId();
        String tk = token("admin");
        MvcResult r = mockMvc.perform(post("/api/orders")
                        .header("Authorization", "Bearer " + tk)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activityId\":" + activityId + ",\"quantity\":1}"))
                .andReturn();
        assertEquals(403, r.getResponse().getStatus());
        JsonNode node = objectMapper.readTree(r.getResponse().getContentAsString());
        assertEquals(40301, node.get("code").asInt());
    }

    @Test
    @DisplayName("团长不能参团购物（角色边界：仅居民可下单，403）")
    void leaderCannotOrder() throws Exception {
        long activityId = onSaleActivityId("leader01");
        String tk = token("leader01");
        MvcResult r = mockMvc.perform(post("/api/orders")
                        .header("Authorization", "Bearer " + tk)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activityId\":" + activityId + ",\"quantity\":1}"))
                .andReturn();
        assertEquals(403, r.getResponse().getStatus());
        JsonNode node = objectMapper.readTree(r.getResponse().getContentAsString());
        assertEquals(40301, node.get("code").asInt(), node.toString());
    }

    @Test
    @DisplayName("我的订单分页")
    void myOrders() throws Exception {
        String tk = token("user03");
        MvcResult r = mockMvc.perform(get("/api/orders?pageNum=1&pageSize=5")
                        .header("Authorization", "Bearer " + tk))
                .andReturn();
        JsonNode node = objectMapper.readTree(r.getResponse().getContentAsString());
        assertEquals(0, node.get("code").asInt());
    }
}
