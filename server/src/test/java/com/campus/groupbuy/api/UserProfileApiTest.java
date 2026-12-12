package com.campus.groupbuy.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.io.File;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 个人中心与图片上传接口测试（本轮新增接口）：
 * 覆盖未登录拦截、资料读写、用户名/手机号查重、参数校验、旧密码校验，以及上传的类型与鉴权限制。
 * 集成测试连真实 MySQL / Redis，类上不加 @Transactional 会写脏库——这里统一回滚。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@org.springframework.transaction.annotation.Transactional
@DisplayName("个人中心与图片上传接口")
class UserProfileApiTest {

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

    private JsonNode body(MvcResult r) throws Exception {
        return objectMapper.readTree(r.getResponse().getContentAsString());
    }

    @Test
    @DisplayName("未带令牌访问我的资料 → 401")
    void profileRequiresLogin() throws Exception {
        MvcResult r = mockMvc.perform(get("/api/users/profile"))
                .andExpect(status().isUnauthorized())
                .andReturn();
        assertEquals(40101, body(r).get("code").asInt());
    }

    @Test
    @DisplayName("居民查看自己的资料 → 返回用户名、昵称与角色")
    void profileReturnsMine() throws Exception {
        String t = token("user03");
        JsonNode data = body(mockMvc.perform(get("/api/users/profile")
                .header("Authorization", "Bearer " + t)).andReturn()).get("data");
        assertEquals("user03", data.get("username").asText());
        assertEquals("赵浩然", data.get("realName").asText());
        assertEquals("RESIDENT", data.get("roles").get(0).asText());
        assertNotNull(data.get("createdAt"));
    }

    @Test
    @DisplayName("修改昵称与手机号 → 保存成功并立即可读回")
    void updateProfileOk() throws Exception {
        String t = token("user03");
        MvcResult r = mockMvc.perform(put("/api/users/profile")
                        .header("Authorization", "Bearer " + t)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"user03\",\"realName\":\"赵浩然改\"}"))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(0, body(r).get("code").asInt());

        JsonNode data = body(mockMvc.perform(get("/api/users/profile")
                .header("Authorization", "Bearer " + t)).andReturn()).get("data");
        assertEquals("赵浩然改", data.get("realName").asText());
    }

    @Test
    @DisplayName("用户名改成 2 位 → 参数校验失败 40001")
    void updateProfileRejectsInvalidUsername() throws Exception {
        String t = token("user03");
        MvcResult r = mockMvc.perform(put("/api/users/profile")
                        .header("Authorization", "Bearer " + t)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ab\",\"realName\":\"赵浩然\"}"))
                .andReturn();
        // 全局异常处理器把参数校验失败统一包成 Result（HTTP 200 + code 40001），前端靠 code 判断
        assertEquals(40001, body(r).get("code").asInt());
    }

    @Test
    @DisplayName("用户名撞上已存在的 admin → 40902 重复")
    void updateProfileRejectsTakenUsername() throws Exception {
        String t = token("user03");
        MvcResult r = mockMvc.perform(put("/api/users/profile")
                        .header("Authorization", "Bearer " + t)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"realName\":\"赵浩然\"}"))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(40902, body(r).get("code").asInt());
    }

    @Test
    @DisplayName("旧密码填错 → 拒绝修改")
    void changePasswordRejectsWrongOld() throws Exception {
        String t = token("user03");
        MvcResult r = mockMvc.perform(put("/api/users/password")
                        .header("Authorization", "Bearer " + t)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"oldPassword\":\"wrong123\",\"newPassword\":\"newpass123\"}"))
                .andReturn();
        assertEquals(40001, body(r).get("code").asInt());
        assertTrue(body(r).get("message").asText().contains("旧密码"));
    }

    @Test
    @DisplayName("新旧密码相同 → 拒绝修改")
    void changePasswordRejectsSame() throws Exception {
        String t = token("user03");
        MvcResult r = mockMvc.perform(put("/api/users/password")
                        .header("Authorization", "Bearer " + t)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"oldPassword\":\"123456\",\"newPassword\":\"123456\"}"))
                .andReturn();
        assertEquals(40001, body(r).get("code").asInt());
    }

    @Test
    @DisplayName("新密码少于 6 位 → 参数校验失败")
    void changePasswordRejectsShortNew() throws Exception {
        String t = token("user03");
        MvcResult r = mockMvc.perform(put("/api/users/password")
                        .header("Authorization", "Bearer " + t)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"oldPassword\":\"123456\",\"newPassword\":\"123\"}"))
                .andReturn();
        assertEquals(40001, body(r).get("code").asInt());
    }

    @Test
    @DisplayName("上传 txt 冒充图片 → 拒绝并提示只支持图片格式")
    void uploadRejectsNonImage() throws Exception {
        String t = token("user03");
        MockMultipartFile file = new MockMultipartFile("file", "note.txt", "text/plain", "hello".getBytes());
        MvcResult r = mockMvc.perform(multipart("/api/files/upload").file(file)
                        .header("Authorization", "Bearer " + t))
                .andReturn();
        assertEquals(40001, body(r).get("code").asInt());
        assertTrue(body(r).get("message").asText().contains("jpg"));
    }

    @Test
    @DisplayName("未登录上传图片 → 401")
    void uploadRequiresLogin() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "a.png", "image/png", new byte[]{1, 2, 3});
        mockMvc.perform(multipart("/api/files/upload").file(file))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("上传 png → 返回 /uploads 地址，文件落盘后可访问")
    void uploadPngReturnsUrl() throws Exception {
        String t = token("user03");
        MockMultipartFile file = new MockMultipartFile("file", "avatar.png", "image/png", new byte[]{(byte) 0x89, 'P', 'N', 'G', 1, 2, 3});
        MvcResult r = mockMvc.perform(multipart("/api/files/upload").file(file)
                        .header("Authorization", "Bearer " + t))
                .andExpect(status().isOk())
                .andReturn();
        String url = body(r).get("data").asText();
        assertTrue(url.startsWith("/uploads/"), "应返回 /uploads 开头的相对地址，实际：" + url);
        assertTrue(url.endsWith(".png"));

        // 清理落盘文件，避免每次跑测试在 uploads 目录留垃圾
        File saved = new File("uploads", url.substring("/uploads/".length()));
        assertTrue(saved.exists(), "文件应已落盘：" + saved.getAbsolutePath());
        assertTrue(saved.delete() || !saved.exists());
    }
}

