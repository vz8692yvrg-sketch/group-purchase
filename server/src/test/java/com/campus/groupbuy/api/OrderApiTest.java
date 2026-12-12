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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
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
    /**
     * 复制一场进行中的活动，造一个「正在售卖、库存充足、没人下过单」的临时场次。
     * 不依赖演示数据的时间与库存，事务结束后自动回滚，不会污染演示库。
     */
    private long onSaleActivityId(String username) {
        java.util.Map<String, Object> base = jdbcTemplate.queryForMap(
                "SELECT product_id, cover_img, pickup_point_id, group_price, target_count, limit_per_user "
                        + "FROM group_activity ORDER BY id LIMIT 1");
        jdbcTemplate.update(
                "INSERT INTO group_activity(product_id, cover_img, pickup_point_id, group_price, target_count, "
                        + "limit_per_user, start_time, end_time, stock, sold, status, version) "
                        + "VALUES (?, ?, ?, ?, ?, ?, DATE_SUB(NOW(), INTERVAL 1 HOUR), "
                        + "DATE_ADD(NOW(), INTERVAL 2 HOUR), 1000, 0, 1, 0)",
                base.get("product_id"), base.get("cover_img"), base.get("pickup_point_id"),
                base.get("group_price"), base.get("target_count"), base.get("limit_per_user"));
        Long id = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        assertTrue(id != null && id > 0, "临时活动创建失败，请先初始化演示数据");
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
    @DisplayName("管理员也能参团（消费能力对所有登录用户开放；已在团内则命中一人一单）")
    void adminCanOrder() throws Exception {
        long activityId = onSaleActivityId();
        MvcResult r = mockMvc.perform(post("/api/orders")
                        .header("Authorization", "Bearer " + token("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activityId\":" + activityId + ",\"quantity\":1}"))
                .andReturn();
        assertNotEquals(403, r.getResponse().getStatus(), "消费接口不应再按角色拒绝");
        JsonNode node = objectMapper.readTree(r.getResponse().getContentAsString());
        int code = node.get("code").asInt();
        assertTrue(code == 0 || code == 40901 || code == 40902, node.toString());
    }

    @Test
    @DisplayName("团长也能参团（回归：曾被后端 403 挡住，前端按钮也点不动）")
    void leaderCanOrder() throws Exception {
        long activityId = onSaleActivityId("leader01");
        MvcResult r = mockMvc.perform(post("/api/orders")
                        .header("Authorization", "Bearer " + token("leader01"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activityId\":" + activityId + ",\"quantity\":1}"))
                .andReturn();
        assertNotEquals(403, r.getResponse().getStatus(), "团长不应被判定为越权");
        JsonNode node = objectMapper.readTree(r.getResponse().getContentAsString());
        int code = node.get("code").asInt();
        assertTrue(code == 0 || code == 40901 || code == 40902, node.toString());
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
