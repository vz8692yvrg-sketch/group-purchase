package com.campus.groupbuy.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class VerifyRequest {

    @NotBlank(message = "核销码不能为空")
    private String verifyCode;
}
