package com.campus.groupbuy.service;

import com.campus.groupbuy.vo.SortingVO;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

public interface SortingService {

    /** 团长查看自己活动的分拣单；不属于自己活动时抛 403 */
    SortingVO detail(Long activityId, Long leaderUserId);

    /** 导出分拣单 Excel */
    void export(Long activityId, Long leaderUserId, HttpServletResponse response) throws IOException;
}
