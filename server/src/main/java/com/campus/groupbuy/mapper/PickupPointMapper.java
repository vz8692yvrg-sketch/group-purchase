package com.campus.groupbuy.mapper;

import com.campus.groupbuy.entity.PickupPoint;
import com.campus.groupbuy.vo.PickupPointVO;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.util.List;

public interface PickupPointMapper {

    @Select("SELECT * FROM pickup_point WHERE leader_user_id = #{leaderUserId} LIMIT 1")
    PickupPoint selectByLeader(Long leaderUserId);

    @Select("SELECT * FROM pickup_point WHERE id = #{id}")
    PickupPoint selectById(Long id);

    /** 后台自提点列表：带上团长姓名，按 id 排序 */
    @Select("SELECT p.id, p.name, p.address, p.leader_user_id, p.status, p.commission_rate, "
            + "u.real_name AS leader_name, u.username AS leader_username, u.phone AS leader_phone "
            + "FROM pickup_point p LEFT JOIN sys_user u ON u.id = p.leader_user_id ORDER BY p.id")
    List<PickupPointVO> selectAllWithLeader();

    /** 团长维护自己自提点的名称与地址（佣金比例与营业状态不允许团长改） */
    @Update("UPDATE pickup_point SET name = #{name}, address = #{address} WHERE id = #{id}")
    int updateInfo(@Param("id") Long id, @Param("name") String name, @Param("address") String address);

    @Update("UPDATE pickup_point SET commission_rate = #{rate} WHERE id = #{id}")
    int updateCommissionRate(@Param("id") Long id, @Param("rate") BigDecimal rate);

    @Update("UPDATE pickup_point SET status = #{status} WHERE id = #{id}")
    int updateStatus(@Param("id") Long id, @Param("status") Integer status);
}