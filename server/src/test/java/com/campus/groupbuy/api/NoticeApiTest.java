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

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@DisplayName("公告接口")
class NoticeApiTest {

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

    @Test
    @DisplayName("管理员发布公告后，首页置顶展示")
    void adminPublishesNotice() throws Exception {
        String tk = token("admin");
        String body = "{\"title\":\"接口测试公告\",\"content\":\"这是一条测试公告\",\"topFlag\":1,\"status\":1}";
        MvcResult created = mockMvc.perform(post("/api/admin/notices")
                        .header("Authorization", "Bearer " + tk)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andReturn();
        JsonNode node = objectMapper.readTree(created.getResponse().getContentAsString());
        assertEquals(0, node.get("code").asInt(), node.toString());

        MvcResult list = mockMvc.perform(get("/api/notices?limit=5")
                        .header("Authorization", "Bearer " + tk))
                .andReturn();
        JsonNode rows = objectMapper.readTree(list.getResponse().getContentAsString()).get("data");
        assertTrue(rows.size() > 0);
        assertEquals("接口测试公告", rows.get(0).get("title").asText());
    }

    @Test
    @DisplayName("居民不能发布公告")
    void residentCannotPublish() throws Exception {
        String tk = token("user03");
        MvcResult r = mockMvc.perform(post("/api/admin/notices")
                        .header("Authorization", "Bearer " + tk)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"越权公告\",\"content\":\"x\"}"))
                .andReturn();
        assertEquals(403, r.getResponse().getStatus());
        assertEquals(40301, objectMapper.readTree(r.getResponse().getContentAsString())
                .get("code").asInt());
    }

    @Test
    @DisplayName("公告标题不能为空")
    void blankTitleRejected() throws Exception {
        String tk = token("admin");
        MvcResult r = mockMvc.perform(post("/api/admin/notices")
                        .header("Authorization", "Bearer " + tk)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"\",\"content\":\"正文\"}"))
                .andReturn();
        assertEquals(40001, objectMapper.readTree(r.getResponse().getContentAsString())
                .get("code").asInt());
    }

    @Test
    @DisplayName("后台公告分页能按关键字查")
    void adminPage() throws Exception {
        String tk = token("admin");
        MvcResult r = mockMvc.perform(get("/api/admin/notices?pageNum=1&pageSize=10&keyword=冷链")
                        .header("Authorization", "Bearer " + tk))
                .andReturn();
        JsonNode data = objectMapper.readTree(r.getResponse().getContentAsString()).get("data");
        assertTrue(data.get("total").asInt() >= 1);
        assertTrue(data.get("list").toString().contains("冷链"));
    }
}
