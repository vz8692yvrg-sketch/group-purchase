package com.campus.groupbuy.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class ActivityCreateRequest {

    @NotNull(message = "商品不能为空")
    private Long productId;

    @NotNull(message = "团购价不能为空")
    @DecimalMin(value = "0.01", message = "团购价必须大于 0")
    private BigDecimal groupPrice;

    @NotNull(message = "成团人数不能为空")
    @Min(value = 2, message = "成团人数至少 2 人")
    private Integer targetCount;

    @NotNull(message = "每人限购不能为空")
    @Min(value = 1, message = "每人限购至少 1 件")
    private Integer limitPerUser;

    @NotNull(message = "开始时间不能为空")
    private LocalDateTime startTime;

    @NotNull(message = "结束时间不能为空")
    @Future(message = "结束时间必须晚于当前时间")
    private LocalDateTime endTime;

    @NotNull(message = "库存不能为空")
    @Min(value = 1, message = "库存至少为 1")
    private Integer stock;
}
