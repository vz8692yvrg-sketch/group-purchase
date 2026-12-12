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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * 鉴权与越权接口测试：把「谁能进来」这条线单独钉住。
 * 三类断言——未登录一律 401；居民拿团长/管理员接口一律 403；商城浏览类接口必须对所有人生效（含未登录）。
 * 角色校验在方法级 @PreAuthorize，抛出的 AccessDeniedException 由全局异常处理器包成 code 40301，
 * 因此这里两种形态都接受（HTTP 403 或被 Result 包装的 40301）。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@org.springframework.transaction.annotation.Transactional
@DisplayName("接口鉴权与越权拦截")
class AuthGuardApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    private JsonNode body(MvcResult r) throws Exception {
        return objectMapper.readTree(r.getResponse().getContentAsString());
    }

    private String token(String username) throws Exception {
        MvcResult r = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"123456\"}"))
                .andReturn();
        return objectMapper.readTree(r.getResponse().getContentAsString())
                .get("data").get("accessToken").asText();
    }

    /** 期待被拒：要么 HTTP 403，要么 HTTP 200 + code 40301 */
    private void assertForbidden(MvcResult r) throws Exception {
        if (r.getResponse().getStatus() == 401) {
            throw new AssertionError("应判越权 403，实际 401", null);
        }
        if (r.getResponse().getStatus() == 403) {
            return;
        }
        JsonNode b = body(r);
        assertEquals(40301, b.get("code").asInt(), "期望越权 40301，实际 " + b);
    }

    /** 期待 401：未登录 */
    private void assertUnauthorized(MvcResult r) throws Exception {
        assertEquals(401, r.getResponse().getStatus(), "期望 401");
        assertEquals(40101, body(r).get("code").asInt());
    }

    // ---------- 一、未登录一律拦下 ----------

    @Test
    @DisplayName("未登录看券列表 → 401")
    void couponsRequireLogin() throws Exception {
        assertUnauthorized(mockMvc.perform(get("/api/coupons")).andReturn());
    }

    @Test
    @DisplayName("未登录看我的券 → 401")
    void myCouponsRequireLogin() throws Exception {
        assertUnauthorized(mockMvc.perform(get("/api/my-coupons")).andReturn());
    }

    @Test
    @DisplayName("未登录看订单详情 → 401")
    void orderDetailRequiresLogin() throws Exception {
        assertUnauthorized(mockMvc.perform(get("/api/orders/1")).andReturn());
    }

    @Test
    @DisplayName("未登录上传图片 → 401")
    void uploadRequiresLogin() throws Exception {
        assertUnauthorized(mockMvc.perform(post("/api/files/upload")).andReturn());
    }

    @Test
    @DisplayName("未登录看平台统计 → 401")
    void adminStatsRequiresLogin() throws Exception {
        assertUnauthorized(mockMvc.perform(get("/api/admin/stats/overview")).andReturn());
    }

    @Test
    @DisplayName("未登录看商品与公告 → 401")
    void productAndNoticeRequireLogin() throws Exception {
        assertUnauthorized(mockMvc.perform(get("/api/products")).andReturn());
        assertUnauthorized(mockMvc.perform(get("/api/notices")).andReturn());
    }

    @Test
    @DisplayName("伪造令牌同样被拒 → 401")
    void forgedTokenRejected() throws Exception {
        assertUnauthorized(mockMvc.perform(get("/api/my-coupons")
                .header("Authorization", "Bearer eyJhbGciOiJIUzI1NiJ9.fake.payload")).andReturn());
    }

    // ---------- 二、公开接口不能被误拦 ----------

    @Test
    @DisplayName("未登录也能浏览活动列表与详情")
    void activitiesArePublic() throws Exception {
        MvcResult list = mockMvc.perform(get("/api/activities")).andReturn();
        assertEquals(200, list.getResponse().getStatus());
        assertEquals(0, body(list).get("code").asInt());

        MvcResult points = mockMvc.perform(get("/api/activities/pickup-points")).andReturn();
        assertEquals(0, body(points).get("code").asInt());
    }

    @Test
    @DisplayName("支付回调对网关开放，但空载荷一律失败而非 401")
    void paymentCallbackIsPublicButValidated() throws Exception {
        MvcResult r = mockMvc.perform(post("/api/payments/callback")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andReturn();
        assertNotEquals(401, r.getResponse().getStatus());
        assertNotEquals(0, body(r).get("code").asInt());
    }

    @Test
    @DisplayName("登录接口不需要令牌：密码错给业务码，而不是先被拦成未登录")
    void authEndpointsArePublic() throws Exception {
        MvcResult r = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"user03\",\"password\":\"wrong-password\"}"))
                .andReturn();
        JsonNode b = body(r);
        assertEquals(40101, b.get("code").asInt());
        assertTrue(b.get("message").asText().length() > 0, "应带回提示文案");
    }

    // ---------- 三、居民越权访问团长/平台接口 ----------

    @Test
    @DisplayName("居民查团长佣金汇总 → 越权")
    void residentCannotSeeLeaderCommission() throws Exception {
        assertForbidden(mockMvc.perform(get("/api/leader/commissions/summary")
                .header("Authorization", "Bearer " + token("user03"))).andReturn());
    }

    @Test
    @DisplayName("居民查平台佣金排行 → 越权")
    void residentCannotSeePlatformRank() throws Exception {
        assertForbidden(mockMvc.perform(get("/api/admin/commissions/rank")
                .header("Authorization", "Bearer " + token("user03"))).andReturn());
    }

    @Test
    @DisplayName("居民查平台用户列表 → 越权")
    void residentCannotListUsers() throws Exception {
        assertForbidden(mockMvc.perform(get("/api/admin/users")
                .header("Authorization", "Bearer " + token("user03"))).andReturn());
    }

    @Test
    @DisplayName("居民改自提点佣金比例 → 越权")
    void residentCannotEditCommissionRate() throws Exception {
        assertForbidden(mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .put("/api/admin/pickup-points/1/commission-rate")
                .header("Authorization", "Bearer " + token("user03"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"rate\":0.5}")).andReturn());
    }

    @Test
    @DisplayName("居民审售后单 → 越权")
    void residentCannotAuditRefund() throws Exception {
        assertForbidden(mockMvc.perform(post("/api/admin/refunds/1/audit")
                .header("Authorization", "Bearer " + token("user03"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"approved\":true}")).andReturn());
    }

    @Test
    @DisplayName("居民发布公告 → 越权")
    void residentCannotPublishNotice() throws Exception {
        assertForbidden(mockMvc.perform(post("/api/admin/notices")
                .header("Authorization", "Bearer " + token("user03"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"越权测试\",\"content\":\"不该成功\"}")).andReturn());
    }

    @Test
    @DisplayName("团长不能动平台佣金与用户管理")
    void leaderCannotReachPlatformOnly() throws Exception {
        String t = token("leader01");
        assertForbidden(mockMvc.perform(get("/api/admin/commissions/summary")
                .header("Authorization", "Bearer " + t)).andReturn());
        assertForbidden(mockMvc.perform(get("/api/admin/users")
                .header("Authorization", "Bearer " + t)).andReturn());
    }

    @Test
    @DisplayName("居民访问团长专属的核销任务 → 越权")
    void residentCannotSeeVerifyTasks() throws Exception {
        assertForbidden(mockMvc.perform(get("/api/verify-tasks")
                .header("Authorization", "Bearer " + token("user03"))).andReturn());
    }

    @Test
    @DisplayName("团长也能购物：我的订单、可领券不再被判越权（回归测试，曾经前端禁用 + 后端 403）")
    void leaderCanShopAsResident() throws Exception {
        String t = token("leader01");
        assertEquals(0, body(mockMvc.perform(get("/api/orders")
                .header("Authorization", "Bearer " + t)).andReturn()).get("code").asInt());
        assertEquals(0, body(mockMvc.perform(get("/api/coupons")
                .header("Authorization", "Bearer " + t)).andReturn()).get("code").asInt());
    }

    @Test
    @DisplayName("管理员也能购物：我的订单可读")
    void adminCanShopAsResident() throws Exception {
        String t = token("admin");
        assertEquals(0, body(mockMvc.perform(get("/api/orders")
                .header("Authorization", "Bearer " + t)).andReturn()).get("code").asInt());
    }

    @Test
    @DisplayName("非本人订单统一按无权处理，不泄露订单是否存在")
    void otherUsersOrderIsHidden() throws Exception {
        MvcResult r = mockMvc.perform(get("/api/orders/1")
                .header("Authorization", "Bearer " + token("user03"))).andReturn();
        JsonNode b = body(r);
        assertTrue(b.get("code").asInt() == 40301 || b.get("code").asInt() == 40401,
                "他人订单应返回 40301/40401，实际 " + b);
    }
}
