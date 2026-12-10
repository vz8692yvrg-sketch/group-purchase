package com.campus.groupbuy.mapper;

import com.campus.groupbuy.dto.ProductQuery;
import com.campus.groupbuy.entity.Product;
import com.campus.groupbuy.vo.CategoryVO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

public interface ProductMapper {

    @Select("SELECT * FROM product WHERE id = #{id}")
    Product selectById(Long id);

    /** 居民/团长可见的在售商品，可按分类与关键字过滤 */
    @Select("<script>"
            + "SELECT * FROM product WHERE status = 1 "
            + "<if test='category != null and category != \"\"'>AND category = #{category} </if>"
            + "<if test='keyword != null and keyword != \"\"'>AND name LIKE CONCAT('%', #{keyword}, '%') </if>"
            + "ORDER BY id"
            + "</script>")
    List<Product> selectOnSale(@Param("category") String category, @Param("keyword") String keyword);

    /** 分类及在售数量：首页筛选条用 */
    @Select("SELECT category AS name, COUNT(*) AS count FROM product WHERE status = 1 "
            + "GROUP BY category ORDER BY COUNT(*) DESC, category")
    List<CategoryVO> selectCategories();

    /** 后台分页：含下架商品 */
    @Select("<script>"
            + "SELECT COUNT(*) FROM product WHERE 1 = 1 "
            + "<if test='q.category != null and q.category != \"\"'>AND category = #{q.category} </if>"
            + "<if test='q.keyword != null and q.keyword != \"\"'>AND name LIKE CONCAT('%', #{q.keyword}, '%') </if>"
            + "<if test='q.status != null'>AND status = #{q.status} </if>"
            + "</script>")
    long countByQuery(@Param("q") ProductQuery query);

    @Select("<script>"
            + "SELECT * FROM product WHERE 1 = 1 "
            + "<if test='q.category != null and q.category != \"\"'>AND category = #{q.category} </if>"
            + "<if test='q.keyword != null and q.keyword != \"\"'>AND name LIKE CONCAT('%', #{q.keyword}, '%') </if>"
            + "<if test='q.status != null'>AND status = #{q.status} </if>"
            + "ORDER BY id DESC LIMIT #{offset}, #{size}"
            + "</script>")
    List<Product> pageByQuery(@Param("q") ProductQuery query,
                              @Param("offset") int offset,
                              @Param("size") int size);

    @Insert("INSERT INTO product(name, cover_img, origin_price, category, description, unit, status) "
            + "VALUES (#{name}, #{coverImg}, #{originPrice}, #{category}, #{description}, #{unit}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Product product);

    @Update("UPDATE product SET name = #{name}, cover_img = #{coverImg}, origin_price = #{originPrice}, "
            + "category = #{category}, description = #{description}, unit = #{unit}, status = #{status} "
            + "WHERE id = #{id}")
    int update(Product product);

    /** 上下架：只改状态，不动其它字段 */
    @Update("UPDATE product SET status = #{status} WHERE id = #{id}")
    int updateStatus(@Param("id") Long id, @Param("status") Integer status);

    @Select("SELECT COUNT(*) FROM product WHERE category = #{category}")
    int countByCategory(@Param("category") String category);

    @Delete("DELETE FROM product WHERE id = #{id}")
    int deleteById(@Param("id") Long id);
}
