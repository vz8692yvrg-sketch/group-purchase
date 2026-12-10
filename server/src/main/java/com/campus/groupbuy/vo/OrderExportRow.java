package com.campus.groupbuy.vo;

import com.alibaba.excel.annotation.ExcelProperty;
import com.alibaba.excel.annotation.write.style.ColumnWidth;
import lombok.Data;

import java.math.BigDecimal;

/**
 * Excel 导出行：订单明细（≥500 行）
 */
@Data
@ColumnWidth(18)
public class OrderExportRow {

    @ExcelProperty("订单号")
    private Long orderId;

    @ExcelProperty("活动ID")
    private Long activityId;

    @ExcelProperty("商品名称")
    private String productName;

    @ExcelProperty("自提点")
    private String pointName;

    @ExcelProperty("团长")
    private String leaderName;

    @ExcelProperty("数量")
    private Integer quantity;

    @ExcelProperty("金额")
    private BigDecimal amount;

    @ExcelProperty("订单状态")
    private String statusText;

    @ExcelProperty("下单时间")
    private String createdAt;
}
