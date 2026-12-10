package com.campus.groupbuy.service.impl;

import com.alibaba.excel.EasyExcel;
import com.campus.groupbuy.mapper.StatsMapper;
import com.campus.groupbuy.service.StatsService;
import com.campus.groupbuy.vo.LeaderRankVO;
import com.campus.groupbuy.vo.OrderExportRow;
import com.campus.groupbuy.vo.StatsOverviewVO;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class StatsServiceImpl implements StatsService {

    private final StatsMapper statsMapper;

    @Override
    public StatsOverviewVO overview() {
        return statsMapper.selectOverview();
    }

    @Override
    public List<LeaderRankVO> leaderRank(Integer limit) {
        return statsMapper.selectLeaderRank(limit == null ? 10 : limit);
    }

    @Override
    public void export(HttpServletResponse response, Long activityId) throws IOException {
        List<OrderExportRow> rows = statsMapper.selectExportRows(activityId);
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("UTF-8");
        String fileName = URLEncoder.encode("团购订单明细", StandardCharsets.UTF_8).replace("+", "%20");
        response.setHeader("Content-Disposition", "attachment;filename*=UTF-8''" + fileName + ".xlsx");
        EasyExcel.write(response.getOutputStream(), OrderExportRow.class)
                .sheet("订单明细")
                .doWrite(rows);
        log.info("导出订单明细 {} 行", rows.size());
    }
}
