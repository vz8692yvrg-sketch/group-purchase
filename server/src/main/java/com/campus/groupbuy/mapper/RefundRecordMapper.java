package com.campus.groupbuy.mapper;

import com.campus.groupbuy.entity.RefundRecord;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

public interface RefundRecordMapper {

    @Insert("INSERT INTO refund_record(order_id, activity_id, amount, status, reason) "
            + "VALUES (#{orderId}, #{activityId}, #{amount}, #{status}, #{reason})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(RefundRecord record);

    @Select("SELECT r.order_id AS orderId, r.activity_id AS activityId, r.amount, r.status, "
            + "r.reason, r.created_at AS createdAt FROM refund_record r "
            + "WHERE r.activity_id = #{activityId}")
    List<Map<String, Object>> selectByActivity(@Param("activityId") Long activityId);
}
