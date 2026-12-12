package com.campus.groupbuy.mapper;

import com.campus.groupbuy.dto.ActivityQuery;
import com.campus.groupbuy.entity.GroupActivity;
import com.campus.groupbuy.vo.ActivityVO;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

public interface GroupActivityMapper {

    /** 组合条件分页查询，SQL 见 mapper/GroupActivityMapper.xml */
    List<ActivityVO> pageQuery(@Param("q") ActivityQuery query);

    /** 详情，含商品与自提点名称 */
    ActivityVO selectVoById(@Param("id") Long id);

    /** 有活动的自提点清单（居民端筛选用），按场次从多到少 */
    @Select("SELECT pp.id, pp.name, COUNT(a.id) AS activity_count "
            + "FROM pickup_point pp JOIN group_activity a ON a.pickup_point_id = pp.id "
            + "WHERE pp.status = 1 "
            + "GROUP BY pp.id, pp.name "
            + "ORDER BY activity_count DESC, pp.id")
    List<com.campus.groupbuy.vo.PickupPointOptionVO> selectPointOptions();

    /** 乐观锁扣减库存：影响行数为 0 表示库存不足 */
    @Update("UPDATE group_activity SET sold = sold + #{qty}, version = version + 1 "
            + "WHERE id = #{id} AND stock - sold >= #{qty}")
    int deductStock(@Param("id") Long id, @Param("qty") Integer qty);

    @Select("SELECT * FROM group_activity WHERE id = #{id}")
    GroupActivity selectById(@Param("id") Long id);

    /** 商品是否已被团购活动引用：被引用时不允许删商品 */
    @Select("SELECT COUNT(*) FROM group_activity WHERE product_id = #{productId}")
    int countByProduct(@Param("productId") Long productId);

    @Select("SELECT * FROM group_activity WHERE status = #{status}")
    List<GroupActivity> selectByStatus(@Param("status") Integer status);

    /** 某商品下还在卖（待开始 / 进行中）的活动：商品下架时统一收口 */
    @Select("SELECT * FROM group_activity WHERE product_id = #{productId} AND status IN (0, 1) ORDER BY id")
    List<GroupActivity> selectOngoingByProduct(@Param("productId") Long productId);

    /** 状态 CAS：只有当前状态符合预期才更新，避免并发重复结算 */
    @Update("UPDATE group_activity SET status = #{to}, version = version + 1 "
            + "WHERE id = #{id} AND status = #{from}")
    int casStatus(@Param("id") Long id, @Param("from") Integer from, @Param("to") Integer to);

    @Insert("INSERT INTO group_activity(product_id, cover_img, pickup_point_id, group_price, target_count, "
            + "limit_per_user, start_time, end_time, stock, sold, status, version) VALUES "
            + "(#{productId}, #{coverImg}, #{pickupPointId}, #{groupPrice}, #{targetCount}, #{limitPerUser}, "
            + "#{startTime}, #{endTime}, #{stock}, 0, #{status}, 0)")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(GroupActivity activity);

    /** 回补数据库已售数（取消订单、失败退款） */
    @Update("UPDATE group_activity SET sold = sold - #{qty}, version = version + 1 "
            + "WHERE id = #{id} AND sold >= #{qty}")
    int releaseStock(@Param("id") Long id, @Param("qty") Integer qty);
}
