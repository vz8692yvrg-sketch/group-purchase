package com.campus.groupbuy.mapper;

import com.campus.groupbuy.vo.CommissionSummaryVO;
import com.campus.groupbuy.vo.CommissionVO;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

public interface CommissionMapper {

    /**
     * 成团时批量计提：一条 INSERT ... SELECT 把该活动下所有已付款订单的佣金算出来，
     * 唯一索引 uk_commission_order 保证重复调用幂等（不会重发）。
     */
    @Insert("INSERT INTO commission(order_id, activity_id, leader_user_id, order_amount, rate, amount, status) "
            + "SELECT o.id, o.activity_id, pp.leader_user_id, o.amount, pp.commission_rate, "
            + "ROUND(o.amount * pp.commission_rate, 2), 0 "
            + "FROM group_order o "
            + "JOIN group_activity a ON a.id = o.activity_id "
            + "JOIN pickup_point pp ON pp.id = a.pickup_point_id "
            + "WHERE o.activity_id = #{activityId} AND o.status IN (2, 3) "
            + "AND pp.leader_user_id IS NOT NULL "
            + "ON DUPLICATE KEY UPDATE commission.id = commission.id")
    int issueForActivity(@Param("activityId") Long activityId);

    /** 核销提货后，该单佣金转为已结算 */
    @Update("UPDATE commission SET status = 1, settled_at = NOW() WHERE order_id = #{orderId} AND status = 0")
    int settleByOrder(@Param("orderId") Long orderId);

    /** 退款通过后，该单佣金作废 */
    @Update("UPDATE commission SET status = 2 WHERE order_id = #{orderId} AND status IN (0, 1)")
    int voidByOrder(@Param("orderId") Long orderId);

    @Select("SELECT IFNULL(SUM(CASE WHEN status = 0 THEN amount END), 0) AS pending_amount, "
            + "IFNULL(SUM(CASE WHEN status = 1 THEN amount END), 0) AS settled_amount, "
            + "IFNULL(SUM(CASE WHEN status = 2 THEN amount END), 0) AS void_amount, "
            + "COUNT(*) AS order_count "
            + "FROM commission WHERE leader_user_id = #{leaderId}")
    CommissionSummaryVO summaryOfLeader(@Param("leaderId") Long leaderId);

    @Select("SELECT IFNULL(SUM(CASE WHEN status = 0 THEN amount END), 0) AS pending_amount, "
            + "IFNULL(SUM(CASE WHEN status = 1 THEN amount END), 0) AS settled_amount, "
            + "IFNULL(SUM(CASE WHEN status = 2 THEN amount END), 0) AS void_amount, "
            + "COUNT(*) AS order_count "
            + "FROM commission")
    CommissionSummaryVO summaryAll();

    List<CommissionVO> pageByLeader(@Param("leaderId") Long leaderId, @Param("status") Integer status);

    List<CommissionVO> pageAll(@Param("status") Integer status);

    /** 团长佣金排行，供后台看板展示 */
    @Select("SELECT u.real_name AS leader_name, COUNT(*) AS order_count, "
            + "ROUND(SUM(c.amount), 2) AS total_amount "
            + "FROM commission c JOIN sys_user u ON u.id = c.leader_user_id "
            + "WHERE c.status IN (0, 1) GROUP BY c.leader_user_id, u.real_name "
            + "ORDER BY total_amount DESC LIMIT 10")
    List<CommissionSummaryVO> rank();
}
