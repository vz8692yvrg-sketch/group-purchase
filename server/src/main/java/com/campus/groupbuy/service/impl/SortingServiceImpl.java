package com.campus.groupbuy.service.impl;

import com.alibaba.excel.EasyExcel;
import com.campus.groupbuy.common.BizException;
import com.campus.groupbuy.common.ResultCode;
import com.campus.groupbuy.mapper.GroupActivityMapper;
import com.campus.groupbuy.mapper.GroupOrderMapper;
import com.campus.groupbuy.service.SortingService;
import com.campus.groupbuy.vo.ActivityVO;
import com.campus.groupbuy.vo.SortingExportRow;
import com.campus.groupbuy.vo.SortingRowVO;
import com.campus.groupbuy.vo.SortingVO;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class SortingServiceImpl implements SortingService {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final GroupActivityMapper activityMapper;
    private final GroupOrderMapper orderMapper;

    @Override
    public SortingVO detail(Long activityId, Long leaderUserId) {
        ActivityVO activity = loadOwnedActivity(activityId, leaderUserId);
        List<SortingRowVO> rows = orderMapper.selectSortingRows(activityId);

        int totalQuantity = 0;
        int pending = 0;
        int verified = 0;
        for (SortingRowVO row : rows) {
            totalQuantity += row.getQuantity() == null ? 0 : row.getQuantity();
            if (row.getStatus() != null && row.getStatus() == 3) {
                verified++;
            } else {
                pending++;
            }
        }

        SortingVO vo = new SortingVO();
        vo.setActivityId(activityId);
        vo.setProductName(activity.getProductName());
        vo.setProductUnit("件");
        vo.setCoverImg(activity.getCoverImg());
        vo.setPickupPointName(activity.getPickupPointName());
        vo.setStatus(activity.getStatus());
        vo.setStartTime(activity.getStartTime());
        vo.setEndTime(activity.getEndTime());
        vo.setTotalQuantity(totalQuantity);
        vo.setOrderCount(rows.size());
        vo.setPendingCount(pending);
        vo.setVerifiedCount(verified);
        vo.setRows(rows);
        return vo;
    }

    @Override
    public void export(Long activityId, Long leaderUserId, HttpServletResponse response) throws IOException {
        SortingVO detail = detail(activityId, leaderUserId);
        List<SortingExportRow> rows = new ArrayList<>();
        int seq = 1;
        for (SortingRowVO row : detail.getRows()) {
            SortingExportRow export = new SortingExportRow();
            export.setSeq(seq++);
            export.setVerifyCode(row.getVerifyCode());
            export.setUserName(row.getUserName());
            export.setPhone(row.getPhone());
            export.setQuantity(row.getQuantity());
            export.setStatusText(row.getStatus() != null && row.getStatus() == 3 ? "已提货" : "待提货");
            export.setPayTime(row.getPayTime() == null ? "" : row.getPayTime().format(TIME_FMT));
            rows.add(export);
        }

        String fileName = URLEncoder.encode("分拣单_" + detail.getProductName(), StandardCharsets.UTF_8)
                .replace("+", "%20");
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Content-Disposition", "attachment;filename*=UTF-8''" + fileName + ".xlsx");
        EasyExcel.write(response.getOutputStream(), SortingExportRow.class)
                .sheet("分拣单")
                .doWrite(rows);
        log.info("导出分拣单 activityId={} 共 {} 行", activityId, rows.size());
    }

    /** 活动必须存在，且属于当前团长的自提点 */
    private ActivityVO loadOwnedActivity(Long activityId, Long leaderUserId) {
        ActivityVO activity = activityMapper.selectVoById(activityId);
        if (activity == null) {
            throw new BizException(ResultCode.NOT_FOUND, "团购活动不存在");
        }
        if (activity.getLeaderId() == null || !activity.getLeaderId().equals(leaderUserId)) {
            throw new BizException(ResultCode.FORBIDDEN, "只能查看自己发起的团购");
        }
        return activity;
    }
}
