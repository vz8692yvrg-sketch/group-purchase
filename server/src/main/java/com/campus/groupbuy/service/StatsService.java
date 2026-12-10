package com.campus.groupbuy.service;

import com.campus.groupbuy.vo.LeaderRankVO;
import com.campus.groupbuy.vo.StatsOverviewVO;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;

public interface StatsService {

    StatsOverviewVO overview();

    List<LeaderRankVO> leaderRank(Integer limit);

    void export(HttpServletResponse response, Long activityId) throws IOException;
}
