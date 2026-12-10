package com.campus.groupbuy.vo;

import com.alibaba.excel.annotation.ExcelProperty;
import com.alibaba.excel.annotation.write.style.ColumnWidth;
import lombok.Data;

/**
 * 分拣单 Excel 导出行
 */
@Data
@ColumnWidth(18)
public class SortingExportRow {

    @ExcelProperty("序号")
    private Integer seq;

    @ExcelProperty("提货码")
    private String verifyCode;

    @ExcelProperty("居民")
    private String userName;

    @ExcelProperty("手机号")
    private String phone;

    @ExcelProperty("数量")
    private Integer quantity;

    @ExcelProperty("状态")
    private String statusText;

    @ExcelProperty("支付时间")
    private String payTime;
}
