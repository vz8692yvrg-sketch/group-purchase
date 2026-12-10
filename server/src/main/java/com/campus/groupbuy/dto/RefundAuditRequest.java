package com.campus.groupbuy.dto;

import lombok.Data;

@Data
public class RefundAuditRequest {

    /** true 通过退款，false 驳回 */
    private Boolean pass;
    private String remark;
}
