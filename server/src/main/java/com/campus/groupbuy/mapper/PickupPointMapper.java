package com.campus.groupbuy.mapper;

import com.campus.groupbuy.entity.PickupPoint;
import org.apache.ibatis.annotations.Select;

public interface PickupPointMapper {

    @Select("SELECT * FROM pickup_point WHERE leader_user_id = #{leaderUserId} LIMIT 1")
    PickupPoint selectByLeader(Long leaderUserId);
}
