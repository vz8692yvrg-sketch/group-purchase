package com.campus.groupbuy.service;

public interface VerifyService {

    /** 团长核销：核销码 + 唯一索引幂等 + 状态 CAS */
    void verify(Long orderId, String verifyCode, String clientIp);
}
