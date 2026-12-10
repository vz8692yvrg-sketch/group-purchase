package com.campus.groupbuy.mapper;

import com.campus.groupbuy.entity.VerifyRecord;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Options;

public interface VerifyRecordMapper {

    /** order_id 唯一索引：重复核销在这里被拒绝 */
    @Insert("INSERT INTO verify_record(order_id, leader_user_id, verify_time, client_ip) "
            + "VALUES (#{orderId}, #{leaderUserId}, NOW(), #{clientIp})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(VerifyRecord record);
}
