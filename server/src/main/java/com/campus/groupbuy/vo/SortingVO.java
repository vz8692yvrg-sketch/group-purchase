package com.campus.groupbuy.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 团长分拣单：一场团购要备多少货、哪些居民还没来取
 */
@Data
public class SortingVO {

    private Long activityId;
    private String productName;
    private String productUnit;
    private String coverImg;
    private String pickupPointName;
    private Integer status;
    private LocalDateTime startTime;
    private LocalDateTime endTime;

    /** 需备货总件数（待提货 + 已核销） */
    private Integer totalQuantity;
    private Integer orderCount;
    private Integer pendingCount;
    private Integer verifiedCount;
    private List<SortingRowVO> rows;
}
