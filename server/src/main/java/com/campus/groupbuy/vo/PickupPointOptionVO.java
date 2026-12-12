package com.campus.groupbuy.vo;

import lombok.Data;

/**
 * 筛选用自提点选项：带上该自提点当前开的团数，居民一眼能看出哪个点有货。
 */
@Data
public class PickupPointOptionVO {

    private Long id;
    private String name;
    /** 该自提点下的活动场次 */
    private Integer activityCount;
}
