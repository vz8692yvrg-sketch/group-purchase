package com.campus.groupbuy.mapper;

import com.campus.groupbuy.entity.RefundApply;
import com.campus.groupbuy.vo.RefundApplyVO;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

public interface RefundApplyMapper {

    @Insert("INSERT INTO refund_apply(order_id, user_id, activity_id, amount, reason, status) "
            + "VALUES (#{orderId}, #{userId}, #{activityId}, #{amount}, #{reason}, 0)")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(RefundApply apply);

    @Select("SELECT * FROM refund_apply WHERE id = #{id}")
    RefundApply selectById(@Param("id") Long id);

    @Select("SELECT * FROM refund_apply WHERE order_id = #{orderId}")
    RefundApply selectByOrder(@Param("orderId") Long orderId);

    /** 审核：只有待审核能改，防止重复审核 */
    @Update("UPDATE refund_apply SET status = #{to}, audit_by = #{auditBy}, audit_time = NOW(), "
            + "audit_remark = #{remark} WHERE id = #{id} AND status = 0")
    int audit(@Param("id") Long id, @Param("to") Integer to,
              @Param("auditBy") Long auditBy, @Param("remark") String remark);

    @Select("SELECT COUNT(*) FROM refund_apply WHERE status = 0")
    int countPending();

    List<RefundApplyVO> pageAdmin(@Param("status") Integer status, @Param("keyword") String keyword);

    List<RefundApplyVO> pageMine(@Param("userId") Long userId);
}
