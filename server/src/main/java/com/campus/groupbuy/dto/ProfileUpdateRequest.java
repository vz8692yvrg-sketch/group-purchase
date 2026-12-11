package com.campus.groupbuy.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 个人资料修改：用户名、昵称、手机号、头像
 */
@Data
public class ProfileUpdateRequest {

    @NotBlank(message = "用户名不能为空")
    @Size(min = 3, max = 20, message = "用户名长度需在 3-20 位之间")
    @Pattern(regexp = "^[A-Za-z0-9_]+$", message = "用户名只能包含字母、数字和下划线")
    private String username;

    @Size(max = 20, message = "昵称最多 20 个字")
    private String realName;

    @Size(max = 20, message = "手机号最多 20 位")
    private String phone;

    @Size(max = 255, message = "头像地址过长")
    private String avatar;
}
