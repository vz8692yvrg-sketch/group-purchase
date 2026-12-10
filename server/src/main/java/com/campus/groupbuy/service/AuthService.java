package com.campus.groupbuy.service;

import com.campus.groupbuy.dto.LoginRequest;
import com.campus.groupbuy.dto.RegisterRequest;
import com.campus.groupbuy.vo.LoginVO;

public interface AuthService {

    Long register(RegisterRequest request);

    LoginVO login(LoginRequest request);

    LoginVO refresh(String refreshToken);
}
