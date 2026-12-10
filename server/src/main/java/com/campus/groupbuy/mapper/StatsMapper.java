package com.campus.groupbuy.mapper;

import com.campus.groupbuy.vo.LeaderRankVO;
import com.campus.groupbuy.vo.OrderExportRow;
import com.campus.groupbuy.vo.StatsOverviewVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface StatsMapper {

    StatsOverviewVO selectOverview();

    List<LeaderRankVO> selectLeaderRank(@Param("limit") Integer limit);

    List<OrderExportRow> selectExportRows(@Param("activityId") Long activityId);
}
