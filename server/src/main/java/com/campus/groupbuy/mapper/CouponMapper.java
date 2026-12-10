package com.campus.groupbuy.mapper;

import com.campus.groupbuy.entity.Coupon;
import com.campus.groupbuy.vo.CouponVO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

public interface CouponMapper {

    @Insert("INSERT INTO coupon(name, threshold, amount, total, received, start_time, end_time, status) "
            + "VALUES (#{name}, #{threshold}, #{amount}, #{total}, 0, #{startTime}, #{endTime}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Coupon coupon);

    @Update("UPDATE coupon SET name = #{name}, threshold = #{threshold}, amount = #{amount}, "
            + "total = #{total}, start_time = #{startTime}, end_time = #{endTime}, status = #{status} "
            + "WHERE id = #{id}")
    int update(Coupon coupon);

    @Delete("DELETE FROM coupon WHERE id = #{id}")
    int deleteById(@Param("id") Long id);

    @Select("SELECT * FROM coupon WHERE id = #{id}")
    Coupon selectById(@Param("id") Long id);

    /** 领券扣减库存：总量领完或已下架时影响行数为 0，天然防超发 */
    @Update("UPDATE coupon SET received = received + 1 "
            + "WHERE id = #{id} AND received < total AND status = 1 "
            + "AND NOW() BETWEEN start_time AND end_time")
    int claim(@Param("id") Long id);

    /** 后台分页（带“我是否已领”标记，管理员看发行情况） */
    @Select("<script>"
            + "SELECT c.*, (c.total - c.received) AS remain "
            + "FROM coupon c WHERE 1 = 1 "
            + "<if test='keyword != null and keyword != \"\"'> AND c.name LIKE CONCAT('%', #{keyword}, '%')</if>"
            + "<if test='status != null'> AND c.status = #{status}</if>"
            + " ORDER BY c.id DESC"
            + "</script>")
    List<CouponVO> pageList(@Param("keyword") String keyword, @Param("status") Integer status);

    /** 居民端可领券列表：只看上架且未过期的，并标记是否已领过 */
    @Select("<script>"
            + "SELECT c.*, (c.total - c.received) AS remain, c.end_time AS end_time, "
            + "EXISTS(SELECT 1 FROM user_coupon uc WHERE uc.coupon_id = c.id AND uc.user_id = #{userId}) AS received_flag "
            + "FROM coupon c WHERE c.status = 1 AND c.end_time > NOW() "
            + "ORDER BY c.amount DESC, c.id DESC"
            + "</script>")
    List<CouponVO> listAvailable(@Param("userId") Long userId);
}

