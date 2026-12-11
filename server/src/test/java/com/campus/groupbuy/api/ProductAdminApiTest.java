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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@DisplayName("后台商品管理接口")
class ProductAdminApiTest {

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
    @DisplayName("管理员新增商品后，在售列表能查到")
    void adminCreatesProduct() throws Exception {
        String tk = token("admin");
        String body = "{\"name\":\"测试用春笋\",\"originPrice\":19.9,\"category\":\"时令蔬菜\","
                + "\"description\":\"接口测试数据\",\"unit\":\"斤\",\"status\":1}";
        MvcResult created = mockMvc.perform(post("/api/admin/products")
                        .header("Authorization", "Bearer " + tk)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andReturn();
        JsonNode node = objectMapper.readTree(created.getResponse().getContentAsString());
        assertEquals(0, node.get("code").asInt(), node.toString());
        long id = node.get("data").asLong();
        assertTrue(id > 0);

        MvcResult list = mockMvc.perform(get("/api/products?keyword=测试用春笋")
                        .header("Authorization", "Bearer " + tk))
                .andReturn();
        JsonNode rows = objectMapper.readTree(list.getResponse().getContentAsString()).get("data");
        assertEquals(1, rows.size());
        assertEquals("时令蔬菜", rows.get(0).get("category").asText());
        assertEquals("斤", rows.get(0).get("unit").asText());
    }

    @Test
    @DisplayName("居民不能进后台商品接口")
    void residentCannotManageProduct() throws Exception {
        String tk = token("user03");
        MvcResult r = mockMvc.perform(post("/api/admin/products")
                        .header("Authorization", "Bearer " + tk)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"越权商品\",\"originPrice\":1,\"category\":\"时令蔬菜\"}"))
                .andReturn();
        assertEquals(403, r.getResponse().getStatus());
        assertEquals(40301, objectMapper.readTree(r.getResponse().getContentAsString())
                .get("code").asInt());
    }

    @Test
    @DisplayName("下架后居民列表查不到，重新上架又能查到")
    void toggleStatus() throws Exception {
        String tk = token("admin");
        mockMvc.perform(patch("/api/admin/products/1/status?status=0")
                .header("Authorization", "Bearer " + tk)).andReturn();

        MvcResult afterOff = mockMvc.perform(get("/api/products?keyword=本地小青菜")
                        .header("Authorization", "Bearer " + tk))
                .andReturn();
        assertEquals(0, objectMapper.readTree(afterOff.getResponse().getContentAsString())
                .get("data").size());

        mockMvc.perform(patch("/api/admin/products/1/status?status=1")
                .header("Authorization", "Bearer " + tk)).andReturn();
        MvcResult afterOn = mockMvc.perform(get("/api/products?keyword=本地小青菜")
                        .header("Authorization", "Bearer " + tk))
                .andReturn();
        assertEquals(1, objectMapper.readTree(afterOn.getResponse().getContentAsString())
                .get("data").size());
    }

    @Test
    @DisplayName("编辑商品价格与描述生效")
    void updateProduct() throws Exception {
        String tk = token("admin");
        String body = "{\"name\":\"本地小青菜\",\"originPrice\":9.99,\"category\":\"时令蔬菜\","
                + "\"description\":\"改了描述\",\"unit\":\"斤\",\"status\":1}";
        MvcResult r = mockMvc.perform(put("/api/admin/products/1")
                        .header("Authorization", "Bearer " + tk)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andReturn();
        assertEquals(0, objectMapper.readTree(r.getResponse().getContentAsString()).get("code").asInt());

        MvcResult list = mockMvc.perform(get("/api/products?keyword=本地小青菜")
                        .header("Authorization", "Bearer " + tk))
                .andReturn();
        JsonNode row = objectMapper.readTree(list.getResponse().getContentAsString()).get("data").get(0);
        assertEquals(9.99, row.get("originPrice").asDouble(), 0.001);
        assertEquals("改了描述", row.get("description").asText());
    }

    @Test
    @DisplayName("被团购引用的商品不能删，返回 40901")
    void deleteUsedProductRejected() throws Exception {
        String tk = token("admin");
        MvcResult r = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/api/admin/products/1")
                        .header("Authorization", "Bearer " + tk))
                .andReturn();
        assertEquals(40901, objectMapper.readTree(r.getResponse().getContentAsString())
                .get("code").asInt());
    }

    @Test
    @DisplayName("分类接口返回分类及在售数量")
    void categories() throws Exception {
        String tk = token("admin");
        MvcResult r = mockMvc.perform(get("/api/products/categories")
                        .header("Authorization", "Bearer " + tk))
                .andReturn();
        JsonNode rows = objectMapper.readTree(r.getResponse().getContentAsString()).get("data");
        assertTrue(rows.size() >= 5, "分类数量应覆盖 8 个大类");
        // 分类按在售数量倒序返回，顺序会随数据变化，这里只校验集合内容而不锁第一条
        boolean hasFruit = false;
        for (JsonNode row : rows) {
            if ("新鲜水果".equals(row.get("name").asText())) {
                hasFruit = true;
                assertTrue(row.get("count").asInt() > 0, "在售数量应大于 0");
            }
        }
        assertTrue(hasFruit, "分类中应包含「新鲜水果」");
    }
}
