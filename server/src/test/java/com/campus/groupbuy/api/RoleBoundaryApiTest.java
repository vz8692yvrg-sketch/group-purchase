package com.campus.groupbuy.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * 三角色边界集成测试：
 * 居民独占购物（下单 / 领券 / 售后），团长独占本点位履约，管理员独占监管与审批。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@DisplayName("角色边界集成测试")
class RoleBoundaryApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;

    private String token(String username) throws Exception {
        MvcResult r = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"123456\"}"))
                .andReturn();
        return objectMapper.readTree(r.getResponse().getContentAsString())
                .get("data").get("accessToken").asText();
    }

    private JsonNode body(MvcResult r) throws Exception {
        return objectMapper.readTree(r.getResponse().getContentAsString());
    }

    /** 插入一场临时「待开始」活动（自提点 1，归属 leader01），事务结束自动回滚 */
    private long pendingActivity() {
        jdbcTemplate.update("INSERT INTO group_activity(product_id, pickup_point_id, group_price, "
                        + "target_count, limit_per_user, start_time, end_time, stock, sold, status) "
                        + "VALUES(1, 1, 9.90, 5, 2, ?, ?, 10, 0, 0)",
                Timestamp.valueOf(LocalDateTime.now().plusHours(1)),
                Timestamp.valueOf(LocalDateTime.now().plusHours(2)));
        Long id = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        assertTrue(id != null && id > 0);
        return id;
    }

    @Test
    @DisplayName("团长也能领券（领券是消费行为，不再是居民专属）")
    void leaderCanReceiveCoupon() throws Exception {
        MvcResult r = mockMvc.perform(post("/api/coupons/1/receive")
                        .header("Authorization", "Bearer " + token("leader01")))
                .andReturn();
        assertNotEquals(403, r.getResponse().getStatus(), "领券接口不应按角色拒绝");
        int code = body(r).get("code").asInt();
        assertTrue(code == 0 || code == 40901 || code == 40902, body(r).toString());
    }

    @Test
    @DisplayName("对非本人订单发起售后 → 40301（防越权操作他人订单）")
    void leaderCannotApplyRefund() throws Exception {
        MvcResult r = mockMvc.perform(post("/api/refunds")
                        .header("Authorization", "Bearer " + token("leader01"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":1,\"reason\":\"测试\"}"))
                .andReturn();
        assertEquals(403, r.getResponse().getStatus());
        assertEquals(40301, body(r).get("code").asInt());
    }

    @Test
    @DisplayName("居民不能访问后台自提点管理")
    void residentCannotListAdminPickupPoints() throws Exception {
        MvcResult r = mockMvc.perform(get("/api/admin/pickup-points")
                        .header("Authorization", "Bearer " + token("user03")))
                .andReturn();
        assertEquals(403, r.getResponse().getStatus());
    }

    @Test
    @DisplayName("团长可以查看自己的自提点")
    void leaderReadsOwnPoint() throws Exception {
        MvcResult r = mockMvc.perform(get("/api/leader/pickup-point")
                        .header("Authorization", "Bearer " + token("leader01")))
                .andReturn();
        JsonNode node = body(r);
        assertEquals(0, node.get("code").asInt(), node.toString());
        assertEquals(1, node.get("data").get("id").asLong());
    }

    @Test
    @DisplayName("团长可以修改自己自提点的名称与地址")
    void leaderUpdatesOwnPoint() throws Exception {
        MvcResult r = mockMvc.perform(put("/api/leader/pickup-point")
                        .header("Authorization", "Bearer " + token("leader01"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"桂花苑自提点（新）\",\"address\":\"宁波市鄞州区桂花路 88 号\"}"))
                .andReturn();
        assertEquals(0, body(r).get("code").asInt());
    }

    @Test
    @DisplayName("团长不能设置佣金比例（比例定义权仅管理员）")
    void leaderCannotSetCommissionRate() throws Exception {
        MvcResult r = mockMvc.perform(put("/api/admin/pickup-points/1/commission-rate")
                        .header("Authorization", "Bearer " + token("leader01"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rate\":0.30}"))
                .andReturn();
        assertEquals(403, r.getResponse().getStatus());
    }

    @Test
    @DisplayName("管理员可以设置自提点佣金比例")
    void adminSetsCommissionRate() throws Exception {
        MvcResult r = mockMvc.perform(put("/api/admin/pickup-points/1/commission-rate")
                        .header("Authorization", "Bearer " + token("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rate\":0.08}"))
                .andReturn();
        assertEquals(0, body(r).get("code").asInt());
    }

    @Test
    @DisplayName("管理员可以停用自提点")
    void adminDisablesPickupPoint() throws Exception {
        MvcResult r = mockMvc.perform(patch("/api/admin/pickup-points/1/status?status=0")
                        .header("Authorization", "Bearer " + token("admin")))
                .andReturn();
        assertEquals(0, body(r).get("code").asInt());
    }

    @Test
    @DisplayName("管理员可以取消任意待开始活动（活动监管权）")
    void adminCancelsPendingActivity() throws Exception {
        long activityId = pendingActivity();
        MvcResult r = mockMvc.perform(patch("/api/activities/" + activityId + "/status?status=3")
                        .header("Authorization", "Bearer " + token("admin")))
                .andReturn();
        assertEquals(0, body(r).get("code").asInt(), body(r).toString());
    }

    @Test
    @DisplayName("团长不能操作其他自提点的活动")
    void leaderCannotTouchOtherPointActivity() throws Exception {
        long activityId = pendingActivity();
        MvcResult r = mockMvc.perform(patch("/api/activities/" + activityId + "/status?status=3")
                        .header("Authorization", "Bearer " + token("leader02")))
                .andReturn();
        assertEquals(403, r.getResponse().getStatus());
        assertEquals(40301, body(r).get("code").asInt());
    }

    @Test
    @DisplayName("管理员封禁居民后该账号无法登录")
    void adminDisablesResidentThenLoginRejected() throws Exception {
        MvcResult disable = mockMvc.perform(patch("/api/admin/users/4/status?status=0")
                        .header("Authorization", "Bearer " + token("admin")))
                .andReturn();
        assertEquals(0, body(disable).get("code").asInt());
        MvcResult login = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"user03\",\"password\":\"123456\"}"))
                .andReturn();
        assertEquals(403, login.getResponse().getStatus());
        assertEquals(40301, body(login).get("code").asInt());
    }

    @Test
    @DisplayName("管理员不能禁用自己的账号")
    void adminCannotDisableSelf() throws Exception {
        MvcResult r = mockMvc.perform(patch("/api/admin/users/1/status?status=0")
                        .header("Authorization", "Bearer " + token("admin")))
                .andReturn();
        assertEquals(403, r.getResponse().getStatus());
        assertEquals(40301, body(r).get("code").asInt());
    }
}