package com.campus.groupbuy.mapper;

import com.campus.groupbuy.entity.UserCoupon;
import com.campus.groupbuy.vo.UserCouponVO;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.util.List;

public interface UserCouponMapper {

    @Insert("INSERT INTO user_coupon(coupon_id, user_id, status) VALUES (#{couponId}, #{userId}, 0)")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(UserCoupon userCoupon);

    @Select("SELECT * FROM user_coupon WHERE id = #{id}")
    UserCoupon selectById(@Param("id") Long id);

    /** 核销扣券：只有未使用才生效，防止同一张券被两笔订单同时用掉 */
    @Update("UPDATE user_coupon SET status = 1, order_id = #{orderId}, used_at = NOW() "
            + "WHERE id = #{id} AND user_id = #{userId} AND status = 0")
    int markUsed(@Param("id") Long id, @Param("userId") Long userId, @Param("orderId") Long orderId);

    /** 订单取消/退款时把券退还给用户 */
    @Update("UPDATE user_coupon SET status = 0, order_id = NULL, used_at = NULL WHERE order_id = #{orderId}")
    int releaseByOrder(@Param("orderId") Long orderId);

    /** 我的券：带券面信息与过期标记 */
    @Select("<script>"
            + "SELECT uc.id, uc.coupon_id, c.name, c.threshold, c.amount, c.end_time, uc.status, "
            + "uc.order_id, uc.received_at, uc.used_at, "
            + "(uc.status = 0 AND c.end_time &lt; NOW()) AS expired "
            + "FROM user_coupon uc JOIN coupon c ON c.id = uc.coupon_id "
            + "WHERE uc.user_id = #{userId} "
            + "<if test='status != null'> AND uc.status = #{status}</if>"
            + " ORDER BY uc.status ASC, c.end_time ASC"
            + "</script>")
    List<UserCouponVO> pageMine(@Param("userId") Long userId, @Param("status") Integer status);

    /** 下单可选券：未使用、券在发放中、未过期、门槛满足；面额大的优先，同额先到期的优先 */
    @Select("SELECT uc.id, uc.coupon_id, c.name, c.threshold, c.amount, c.end_time, uc.status "
            + "FROM user_coupon uc JOIN coupon c ON c.id = uc.coupon_id "
            + "WHERE uc.user_id = #{userId} AND uc.status = 0 AND c.status = 1 "
            + "AND c.end_time >= NOW() "
            + "AND c.threshold <= #{amount} ORDER BY c.amount DESC, c.end_time ASC")
    List<UserCouponVO> listUsable(@Param("userId") Long userId, @Param("amount") BigDecimal amount);
}


