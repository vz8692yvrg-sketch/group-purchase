package com.campus.groupbuy.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginVO {

    private Long userId;
    private String username;
    /** 昵称/真实姓名，前台优先展示 */
    private String realName;
    /** 头像地址 */
    private String avatar;
    private String accessToken;
    private String refreshToken;
    private List<String> roles;
}
