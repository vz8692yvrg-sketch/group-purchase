package com.campus.groupbuy.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 团长维护自己自提点的基础信息（名称 / 地址）
 */
@Data
public class PickupPointUpdateRequest {

    @NotBlank(message = "自提点名称不能为空")
    @Size(max = 64, message = "自提点名称最长 64 个字符")
    private String name;

    @NotBlank(message = "自提点地址不能为空")
    @Size(max = 255, message = "自提点地址最长 255 个字符")
    private String address;
}