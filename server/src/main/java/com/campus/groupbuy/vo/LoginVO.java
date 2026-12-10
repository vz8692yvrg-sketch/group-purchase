package com.campus.groupbuy.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
public class LoginVO {

    private Long userId;
    private String username;
    private String accessToken;
    private String refreshToken;
    private List<String> roles;
}
