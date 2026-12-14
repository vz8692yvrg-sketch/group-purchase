package com.campus.groupbuy.mapper;

import com.campus.groupbuy.dto.OrderQuery;
import com.campus.groupbuy.entity.GroupOrder;
import com.campus.groupbuy.vo.OrderVO;
import com.campus.groupbuy.vo.ParticipantVO;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

public interface GroupOrderMapper {

    @Insert("INSERT INTO group_order(activity_id, user_id, quantity, amount, discount_amount, "
            + "user_coupon_id, active_flag, status, verify_code, version) VALUES (#{activityId}, "
            + "#{userId}, #{quantity}, #{amount}, #{discountAmount}, #{userCouponId}, #{activeFlag}, "
            + "#{status}, #{verifyCode}, 0)")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(GroupOrder order);

    @Select("SELECT * FROM group_order WHERE id = #{id}")
    GroupOrder selectById(@Param("id") Long id);

    /** 详情（带商品名与自提点名），SQL 见 GroupOrderMapper.xml */
    OrderVO selectVoById(@Param("id") Long id);

    @Select("SELECT * FROM group_order WHERE verify_code = #{code}")
    GroupOrder selectByVerifyCode(@Param("code") String code);

    /** 支付：只有待支付才允许改，天然防重复支付 */
    @Update("UPDATE group_order SET status = 1, pay_time = NOW() WHERE id = #{id} AND status = 0")
    int markPaid(@Param("id") Long id);

    /** 状态 CAS 通用更新 */
    @Update("UPDATE group_order SET status = #{to} WHERE id = #{id} AND status = #{from}")
    int casStatus(@Param("id") Long id, @Param("from") Integer from, @Param("to") Integer to);

    /** 取消：释放一人一单占位（active_flag 置空） */
    @Update("UPDATE group_order SET status = 4, active_flag = NULL WHERE id = #{id} AND status = 0")
    int cancel(@Param("id") Long id);

    @Update("UPDATE group_order SET verify_time = NOW() WHERE id = #{id}")
    int markVerifyTime(@Param("id") Long id);

    /** 已参团成员（详情页头像墙用）：只取已付款的订单，最近的排在前面 */
    @Select("SELECT u.real_name AS name, u.avatar AS avatar FROM group_order o "
            + "JOIN sys_user u ON u.id = o.user_id "
            + "WHERE o.activity_id = #{activityId} AND o.status IN (1,2,3) "
            + "ORDER BY o.pay_time DESC, o.id DESC LIMIT #{limit}")
    List<ParticipantVO> selectParticipants(@Param("activityId") Long activityId,
                                           @Param("limit") int limit);

    /** 该活动下可退款订单（拼团失败 / 已支付未提货，终止场景可能还有待提货） */
    @Select("SELECT * FROM group_order WHERE activity_id = #{activityId} AND status IN (1,2,6)")
    List<GroupOrder> selectRefundable(@Param("activityId") Long activityId);

    /** 拼团失败：把本场所有「拼团中」订单统一置为「拼团失败（待退款）」，可重复调用 */
    @Update("UPDATE group_order SET status = 6 WHERE activity_id = #{activityId} AND status = 1")
    int failGroupOrders(@Param("activityId") Long activityId);

    /** 兜底扫描：拼团失败未退款的订单，以及活动已结束/终止却还卡在「拼团中」的漏网订单 */
    @Select("SELECT o.* FROM group_order o JOIN group_activity a ON a.id = o.activity_id "
            + "WHERE o.status = 6 OR (o.status = 1 AND a.status IN (2, 3))")
    List<GroupOrder> selectStuckOrders();

    /** 退款后作废核销码：已退款的单不该再留可核销的码 */
    @Update("UPDATE group_order SET verify_code = NULL WHERE id = #{orderId}")
    int clearVerifyCode(@Param("orderId") Long orderId);

    /** 活动失败时关闭该活动下所有未支付订单，并释放一人一单占位 */
    @Update("UPDATE group_order SET status = 4, active_flag = NULL "
            + "WHERE activity_id = #{activityId} AND status = 0")
    int cancelUnpaidByActivity(@Param("activityId") Long activityId);

    /** 该活动下未支付订单占用的件数（收团 / 终止时用于回补库存） */
    @Select("SELECT IFNULL(SUM(quantity), 0) FROM group_order WHERE activity_id = #{activityId} AND status = 0")
    int sumUnpaidQuantity(@Param("activityId") Long activityId);

    /** 我的订单分页，SQL 见 GroupOrderMapper.xml */
    List<OrderVO> pageByUser(@Param("userId") Long userId, @Param("q") OrderQuery query);

    /** 团长待核销列表 */
    List<OrderVO> pageVerifyTasks(@Param("pointId") Long pointId, @Param("q") OrderQuery query);

    /** 团长查看本自提点下居民的参团订单 */
    List<OrderVO> pageByPoint(@Param("pointId") Long pointId, @Param("q") OrderQuery query);

    /** 管理员查看全平台订单 */
    List<OrderVO> pageAll(@Param("q") OrderQuery query);

    @Select("SELECT COUNT(*) FROM group_order WHERE activity_id = #{activityId} AND user_id = #{userId} "
            + "AND active_flag IS NOT NULL")
    int countActiveByUser(@Param("activityId") Long activityId, @Param("userId") Long userId);

    /**
     * 已付款人数：一人一单，订单数即人数。
     * 含「已支付（拼团中）」「待提货」「已核销」三种状态，都是真金白银付过钱的。
     */
    @Select("SELECT COUNT(*) FROM group_order WHERE activity_id = #{activityId} AND status IN (1, 2, 3)")
    int countPaidByActivity(@Param("activityId") Long activityId);

    /**
     * 成团：把本场所有「已支付（拼团中）」的订单统一转成「待提货」，
     * 核销码随之生效。对已经是待提货 / 已核销的订单无副作用，可重复调用。
     */
    @Update("UPDATE group_order SET status = 2 WHERE activity_id = #{activityId} AND status = 1")
    int promoteAllToPickup(@Param("activityId") Long activityId);

    /** 分拣单明细：该活动下待提货与已核销的订单，SQL 见 GroupOrderMapper.xml */
    List<com.campus.groupbuy.vo.SortingRowVO> selectSortingRows(@Param("activityId") Long activityId);
}

